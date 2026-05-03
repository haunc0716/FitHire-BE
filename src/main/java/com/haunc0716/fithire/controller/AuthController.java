package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.auth.request.GoogleAuthRequest;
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
@Tag(
        name = "Auth API",
        description = "Nhóm API xác thực của FitHire: đăng nhập Google, làm mới token, lấy thông tin người dùng hiện tại và đăng xuất."
)
public class AuthController {

    private final AuthService authService;

    /**
     * Dùng để đăng nhập bằng Google ID Token.
     * Nếu hợp lệ, API trả về access token và ghi refresh token vào HttpOnly cookie.
     */
    @PostMapping("/google")
    @Operation(
            summary = "Đăng nhập Google",
            description = "Xác thực Google ID Token, tạo phiên đăng nhập mới và trả về thông tin người dùng kèm access token."
    )
    public ResponseEntity<AuthResponse> googleLogin(
            @Valid @RequestBody GoogleAuthRequest request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.authenticateWithGoogle(request.idToken(), response));
    }

    /**
     * Dùng refresh token trong cookie để cấp lại access token mới khi access token cũ hết hạn.
     */
    @PostMapping("/refresh")
    @Operation(
            summary = "Làm mới access token",
            description = "Đọc refresh token từ cookie, xoay vòng refresh token và trả về access token mới."
    )
    public ResponseEntity<AccessTokenResponse> refresh(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(authService.refresh(request, response));
    }

    /**
     * Trả về thông tin tài khoản của người dùng đang đăng nhập.
     */
    @GetMapping("/me")
    @Operation(
            summary = "Lấy thông tin người dùng hiện tại",
            description = "Yêu cầu access token hợp lệ trong header Authorization và trả về hồ sơ người dùng đang đăng nhập."
    )
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal AuthUserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(authService.me(principal));
    }

    /**
     * Thu hồi refresh token hiện tại và xóa cookie để kết thúc phiên đăng nhập.
     */
    @PostMapping("/logout")
    @Operation(
            summary = "Đăng xuất",
            description = "Vô hiệu hóa refresh token hiện tại và xóa cookie refresh token trên client."
    )
    public ResponseEntity<Void> logout(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        authService.logout(request, response);
        return ResponseEntity.noContent().build();
    }
}
