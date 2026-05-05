package com.haunc0716.fithire.service;

import com.haunc0716.fithire.configuration.AuthProperties;
import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.auth.model.GoogleUserInfo;
import com.haunc0716.fithire.dto.auth.response.AccessTokenResponse;
import com.haunc0716.fithire.dto.auth.response.AuthResponse;
import com.haunc0716.fithire.dto.user.response.UserResponse;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.exception.UnauthorizedException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final GoogleTokenVerifierService googleTokenVerifierService;
    private final UserService userService;
    private final UserSubscriptionProvisioningService userSubscriptionProvisioningService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuthProperties authProperties;

    @Transactional
    public AuthResponse authenticateWithGoogle(String idToken, HttpServletResponse response) {
        GoogleUserInfo googleUserInfo = googleTokenVerifierService.verify(idToken);
        User user = userService.handleGoogleLogin(googleUserInfo);
        userSubscriptionProvisioningService.ensureDefaultFreeSubscription(user);

        refreshTokenService.revokeAllByUser(user);
        String refreshToken = refreshTokenService.issueRefreshToken(user);
        writeRefreshCookie(response, refreshToken, false);

        String accessToken = jwtService.generateAccessToken(user);
        return new AuthResponse(
                accessToken,
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds(),
                UserResponse.from(user)
        );
    }

    @Transactional
    public AccessTokenResponse refresh(HttpServletRequest request, HttpServletResponse response) {
        String refreshToken = getRefreshTokenFromCookie(request);

        RefreshTokenService.RotatedToken rotatedToken = refreshTokenService.rotate(refreshToken);
        User user = userService.getActiveUserOrThrow(rotatedToken.user().getId());

        writeRefreshCookie(response, rotatedToken.refreshToken(), false);
        return new AccessTokenResponse(
                jwtService.generateAccessToken(user),
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds()
        );
    }

    @Transactional(readOnly = true)
    public UserResponse me(AuthUserPrincipal principal) {
        User user = userService.getActiveUserOrThrow(principal.userId());
        return UserResponse.from(user);
    }

    @Transactional
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        readRefreshTokenCookie(request).ifPresent(refreshTokenService::revoke);
        writeRefreshCookie(response, "", true);
    }

    private String getRefreshTokenFromCookie(HttpServletRequest request) {
        return readRefreshTokenCookie(request)
                .orElseThrow(() -> new UnauthorizedException("Refresh token not found."));
    }

    private java.util.Optional<String> readRefreshTokenCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return java.util.Optional.empty();
        }

        return Arrays.stream(cookies)
                .filter(cookie -> authProperties.getRefreshCookieName().equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .filter(value -> !value.isBlank());
    }

    private void writeRefreshCookie(HttpServletResponse response, String token, boolean clear) {
        long refreshDurationDays = authProperties.getJwt().getRefreshTokenExpirationDays();
        Duration maxAge = clear ? Duration.ZERO : Duration.ofDays(refreshDurationDays);

        ResponseCookie cookie = ResponseCookie.from(authProperties.getRefreshCookieName(), token)
                .httpOnly(true)
                .secure(authProperties.isRefreshCookieSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
