package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.user.request.UpdateProfileRequest;
import com.haunc0716.fithire.dto.user.response.UserResponse;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.entity.UserTag;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.repository.UserTagRepository;
import com.haunc0716.fithire.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Comparator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "API Người dùng", description = "Quản lý hồ sơ người dùng hiện tại.")
public class UserController {

    private static final String CULTURAL_FIT_SOURCE = "CULTURAL_FIT_ASSESSMENT";

    private final UserService userService;
    private final UserTagRepository userTagRepository;

    @GetMapping("/me")
    @Operation(
            summary = "Lấy hồ sơ hiện tại",
            description = "Trả về hồ sơ của người dùng đang đăng nhập."
    )
    public ResponseEntity<UserResponse> myProfile(@AuthenticationPrincipal AuthUserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }

        User user = userService.getActiveUserOrThrow(principal.userId());

        String primaryCulture = userTagRepository.findByUserIdAndSource(user.getId(), CULTURAL_FIT_SOURCE).stream()
                .filter(ut -> ut.getTag() != null && ut.getTag().getCultureType() != null)
                .max(Comparator.comparing(UserTag::getScore))
                .map(ut -> ut.getTag().getCultureType().name())
                .orElse(null);

        boolean culturalFitCompleted = userTagRepository.existsByUserIdAndSource(user.getId(), CULTURAL_FIT_SOURCE);

        return ResponseEntity.ok(UserResponse.from(user, culturalFitCompleted, primaryCulture));
    }

    @PutMapping("/me")
    @Operation(
            summary = "Cập nhật hồ sơ hiện tại",
            description = "Cập nhật thông tin cơ bản của người dùng đang đăng nhập."
    )
    public ResponseEntity<UserResponse> updateMyProfile(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }

        User user = userService.updateProfile(principal.userId(), request.fullName(), request.avatarUrl());
        return ResponseEntity.ok(UserResponse.from(user));
    }
}
