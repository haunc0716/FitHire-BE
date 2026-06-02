package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.subscription.request.SubscriptionUpsertRequest;
import com.haunc0716.fithire.dto.subscription.response.AdminSubscriptionResponse;
import com.haunc0716.fithire.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/subscriptions")
@RequiredArgsConstructor
@Tag(name = "API Quản trị Gói dịch vụ", description = "CRUD gói dịch vụ dành cho quản trị viên.")
public class AdminSubscriptionController {

    private final SubscriptionService subscriptionService;

    @GetMapping
    @Operation(summary = "Lấy danh sách gói dịch vụ", description = "Lấy toàn bộ gói, bao gồm ACTIVE và INACTIVE.")
    public ResponseEntity<List<AdminSubscriptionResponse>> getAll() {
        return ResponseEntity.ok(subscriptionService.getAllSubscriptionsForAdmin());
    }

    @GetMapping("/feature-options")
    @Operation(summary = "Lấy danh sách feature khả dụng", description = "Lấy các feature ACTIVE để admin chọn khi cấu hình gói.")
    public ResponseEntity<List<com.haunc0716.fithire.dto.subscription.response.AdminFeatureOptionResponse>> getFeatureOptions() {
        return ResponseEntity.ok(subscriptionService.getActiveFeatureOptionsForAdmin());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy chi tiết gói dịch vụ", description = "Lấy thông tin 1 gói theo id.")
    public ResponseEntity<AdminSubscriptionResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.getSubscriptionByIdForAdmin(id));
    }

    @PostMapping
    @Operation(summary = "Tạo gói dịch vụ", description = "Tạo mới gói dịch vụ.")
    public ResponseEntity<AdminSubscriptionResponse> create(@Valid @RequestBody SubscriptionUpsertRequest request) {
        return ResponseEntity.ok(subscriptionService.createSubscription(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật gói dịch vụ", description = "Cập nhật toàn bộ thông tin gói theo id.")
    public ResponseEntity<AdminSubscriptionResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SubscriptionUpsertRequest request
    ) {
        return ResponseEntity.ok(subscriptionService.updateSubscription(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Xóa (ẩn) gói dịch vụ",
            description = "Soft-delete: đánh dấu deleted=true, status=INACTIVE. "
                    + "Cho phép xóa ngay cả khi đã có user đăng ký, "
                    + "tránh vi phạm FK constraint từ user_subscriptions và payments. "
                    + "Gói sẽ tự ẩn khỏi trang pricing của user và khỏi danh sách quản lý."
    )
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        subscriptionService.deleteSubscription(id);
        return ResponseEntity.noContent().build();
    }
}
