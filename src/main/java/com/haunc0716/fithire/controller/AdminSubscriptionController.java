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
@Tag(name = "Admin Subscription API", description = "CRUD gói subscription dành cho quản trị viên.")
public class AdminSubscriptionController {

    private final SubscriptionService subscriptionService;

    @GetMapping
    @Operation(summary = "Lấy danh sách subscription", description = "Lấy toàn bộ gói, bao gồm ACTIVE và INACTIVE.")
    public ResponseEntity<List<AdminSubscriptionResponse>> getAll() {
        return ResponseEntity.ok(subscriptionService.getAllSubscriptionsForAdmin());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy chi tiết subscription", description = "Lấy thông tin 1 gói theo id.")
    public ResponseEntity<AdminSubscriptionResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionService.getSubscriptionByIdForAdmin(id));
    }

    @PostMapping
    @Operation(summary = "Tạo subscription", description = "Tạo mới gói subscription.")
    public ResponseEntity<AdminSubscriptionResponse> create(@Valid @RequestBody SubscriptionUpsertRequest request) {
        return ResponseEntity.ok(subscriptionService.createSubscription(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật subscription", description = "Cập nhật toàn bộ thông tin gói theo id.")
    public ResponseEntity<AdminSubscriptionResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SubscriptionUpsertRequest request
    ) {
        return ResponseEntity.ok(subscriptionService.updateSubscription(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa subscription", description = "Xóa gói nếu chưa phát sinh đăng ký người dùng.")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        subscriptionService.deleteSubscription(id);
        return ResponseEntity.noContent().build();
    }
}

