package com.haunc0716.fithire.service;

import com.haunc0716.fithire.configuration.AuthProperties;
import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.auth.model.GoogleUserInfo;
import com.haunc0716.fithire.dto.auth.response.AccessTokenResponse;
import com.haunc0716.fithire.dto.auth.response.AuthResponse;
import com.haunc0716.fithire.dto.auth.response.ForgotPasswordResponse;
import com.haunc0716.fithire.dto.user.response.UserResponse;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.exception.UnauthorizedException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String FORGOT_PASSWORD_GENERIC_MESSAGE =
            "Nếu email tồn tại, chúng tôi đã gửi hướng dẫn đặt lại mật khẩu.";

    private final GoogleTokenVerifierService googleTokenVerifierService;
    private final UserService userService;
    private final UserSubscriptionProvisioningService userSubscriptionProvisioningService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuthProperties authProperties;
    private final AuthMailService authMailService;
    private final ForgotPasswordRateLimitService forgotPasswordRateLimitService;

    @Transactional
    public AuthResponse authenticateWithGoogle(String idToken, HttpServletResponse response) {
        GoogleUserInfo googleUserInfo = googleTokenVerifierService.verify(idToken);
        UserService.GoogleLoginResult loginResult = userService.handleGoogleLogin(googleUserInfo);
        User user = loginResult.user();

        if (loginResult.isNewUser() && loginResult.generatedPassword() != null) {
            authMailService.sendGoogleInitialPassword(user, loginResult.generatedPassword());
        }

        userSubscriptionProvisioningService.ensureDefaultFreeSubscription(user);
        return startSession(user, response);
    }

    @Transactional
    public AuthResponse register(String email, String password, String fullName, HttpServletResponse response) {
        UserService.RegistrationResult registrationResult = userService.registerWithEmailPassword(email, password, fullName);
        authMailService.sendEmailVerificationCode(
                registrationResult.user(),
                registrationResult.verificationCode(),
                authProperties.getEmailVerificationCodeExpirationMinutes()
        );
        return startSession(registrationResult.user(), response);
    }

    @Transactional
    public AuthResponse login(String email, String password, HttpServletResponse response) {
        User user = userService.authenticateWithEmailPassword(email, password);
        userSubscriptionProvisioningService.ensureDefaultFreeSubscription(user);
        return startSession(user, response);
    }

    @Transactional
    public AuthResponse verifyEmail(String email, String code, HttpServletResponse response) {
        UserService.VerificationResult verificationResult = userService.verifyEmail(email, code);
        userSubscriptionProvisioningService.ensureDefaultFreeSubscription(verificationResult.user());
        return startSession(verificationResult.user(), response);
    }

    @Transactional
    public void resendVerificationCode(String email) {
        Optional<UserService.ResendVerificationResult> resendResult = userService.resendVerificationCode(email);
        if (resendResult.isEmpty()) {
            return;
        }

        authMailService.sendEmailVerificationCode(
                resendResult.get().user(),
                resendResult.get().verificationCode(),
                authProperties.getEmailVerificationCodeExpirationMinutes()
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

    @Transactional
    public void changePassword(AuthUserPrincipal principal, String oldPassword, String newPassword) {
        User user = userService.changePassword(principal.userId(), oldPassword, newPassword);
        refreshTokenService.revokeAllByUser(user);
    }

    @Transactional
    public ForgotPasswordResponse forgotPassword(String email) {
        String normalizedEmail = normalizeEmail(email);
        if (!forgotPasswordRateLimitService.isAllowed(normalizedEmail)) {
            return new ForgotPasswordResponse(FORGOT_PASSWORD_GENERIC_MESSAGE);
        }

        Optional<UserService.PasswordResetTokenIssue> issue = userService.issuePasswordResetToken(normalizedEmail);
        if (issue.isPresent()) {
            authMailService.sendPasswordResetToken(
                    issue.get().user(),
                    issue.get().rawToken(),
                    authProperties.getPasswordResetTokenExpirationMinutes()
            );
        }

        return new ForgotPasswordResponse(FORGOT_PASSWORD_GENERIC_MESSAGE);
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        User user = userService.resetPassword(token, newPassword);
        refreshTokenService.revokeAllByUser(user);
    }

    @Transactional
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        readRefreshTokenCookie(request).ifPresent(refreshTokenService::revoke);
        writeRefreshCookie(response, "", true);
    }

    private AuthResponse startSession(User user, HttpServletResponse response) {
        refreshTokenService.revokeAllByUser(user);
        String refreshToken = refreshTokenService.issueRefreshToken(user);
        writeRefreshCookie(response, refreshToken, false);

        return new AuthResponse(
                jwtService.generateAccessToken(user),
                "Bearer",
                jwtService.getAccessTokenExpirationSeconds(),
                UserResponse.from(user)
        );
    }

    private String getRefreshTokenFromCookie(HttpServletRequest request) {
        return readRefreshTokenCookie(request)
                .orElseThrow(() -> new UnauthorizedException("Refresh token not found."));
    }

    private Optional<String> readRefreshTokenCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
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

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}

