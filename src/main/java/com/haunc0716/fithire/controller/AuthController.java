package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.auth.request.ChangePasswordRequest;
import com.haunc0716.fithire.dto.auth.request.EmailPasswordLoginRequest;
import com.haunc0716.fithire.dto.auth.request.EmailPasswordRegisterRequest;
import com.haunc0716.fithire.dto.auth.request.ForgotPasswordRequest;
import com.haunc0716.fithire.dto.auth.request.GoogleAuthRequest;
import com.haunc0716.fithire.dto.auth.request.ResendVerificationCodeRequest;
import com.haunc0716.fithire.dto.auth.request.ResetPasswordRequest;
import com.haunc0716.fithire.dto.auth.request.VerifyEmailRequest;
import com.haunc0716.fithire.dto.auth.response.AccessTokenResponse;
import com.haunc0716.fithire.dto.auth.response.AuthResponse;
import com.haunc0716.fithire.dto.user.response.UserResponse;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "API Xác thực", description = "Các API xác thực và phân quyền.")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/google")
    @Operation(summary = "Đăng nhập bằng Google")
    public ResponseEntity<AuthResponse> googleLogin(
            @Valid @RequestBody GoogleAuthRequest request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.authenticateWithGoogle(request.idToken(), response));
    }

    @PostMapping("/register")
    @Operation(summary = "Đăng ký bằng email và mật khẩu")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody EmailPasswordRegisterRequest request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.register(
                request.email(),
                request.password(),
                request.fullName(),
                response
        ));
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập bằng email và mật khẩu")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody EmailPasswordLoginRequest request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.login(request.email(), request.password(), response));
    }

    @PostMapping("/verify-email")
    @Operation(summary = "Xác thực email bằng mã OTP")
    public ResponseEntity<AuthResponse> verifyEmail(
            @Valid @RequestBody VerifyEmailRequest request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.verifyEmail(request.email(), request.code(), response));
    }

    @PostMapping("/resend-verification-code")
    @Operation(summary = "Gửi lại mã xác thực email")
    public ResponseEntity<Void> resendVerificationCode(
            @Valid @RequestBody ResendVerificationCodeRequest request
    ) {
        authService.resendVerificationCode(request.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/refresh")
    @Operation(summary = "Làm mới access token")
    public ResponseEntity<AccessTokenResponse> refresh(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.refresh(request, response));
    }

    @GetMapping("/me")
    @Operation(summary = "Lấy hồ sơ người dùng hiện tại")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal AuthUserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(authService.me(principal));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Đổi mật khẩu")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        authService.changePassword(principal, request.oldPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Gửi yêu cầu đặt lại mật khẩu")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Đặt lại mật khẩu bằng token")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    @Operation(summary = "Đăng xuất")
    public ResponseEntity<Void> logout(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        authService.logout(request, response);
        return ResponseEntity.noContent().build();
    }
}
