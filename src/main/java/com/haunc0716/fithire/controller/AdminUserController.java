package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.user.request.AdminUserStatusUpdateRequest;
import com.haunc0716.fithire.dto.user.response.UserResponse;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.entity.UserTag;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.repository.UserTagRepository;
import com.haunc0716.fithire.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@io.swagger.v3.oas.annotations.tags.Tag(name = "API Quản trị Người dùng", description = "Các API dành cho quản trị người dùng.")
public class AdminUserController {

    private final UserService userService;
    private final UserTagRepository userTagRepository;

    @GetMapping
    @Operation(
            summary = "Lấy danh sách người dùng",
            description = "Chỉ ADMIN mới gọi được endpoint này."
    )
    public ResponseEntity<List<UserResponse>> getUsers() {
        List<User> users = userService.getAllUsersForAdmin();
        List<Long> userIds = users.stream().map(User::getId).toList();

        // Fetch all primary culture tags for these users efficiently
        Map<Long, String> userCultures = userTagRepository.findAll().stream()
                .filter(ut -> userIds.contains(ut.getUser().getId()) && ut.getTag() != null && ut.getTag().getCultureType() != null)
                .sorted(Comparator.comparing(UserTag::getScore).reversed())
                .collect(Collectors.toMap(
                        ut -> ut.getUser().getId(),
                        ut -> ut.getTag().getCultureType().name(),
                        (existing, replacement) -> existing // Keep the one with highest score
                ));

        List<UserResponse> response = users.stream()
                .map(user -> UserResponse.from(user, userCultures.get(user.getId())))
                .toList();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Lấy chi tiết người dùng",
            description = "Chỉ ADMIN mới gọi được endpoint này."
    )
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id) {
        User user = userService.getUserByIdForAdmin(id);
        return ResponseEntity.ok(UserResponse.from(user));
    }

    @PutMapping("/{id}/status")
    @Operation(
            summary = "Cập nhật trạng thái tài khoản",
            description = "Cho phép ACTIVE/INACTIVE/BLOCKED và không cho admin tự khóa tài khoản của chính mình."
    )
    public ResponseEntity<UserResponse> updateUserStatus(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody AdminUserStatusUpdateRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        User user = userService.updateUserStatusForAdmin(principal.userId(), id, request.status());
        return ResponseEntity.ok(UserResponse.from(user));
    }
}
