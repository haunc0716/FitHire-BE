package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.subscription.request.CheckoutRequest;
import com.haunc0716.fithire.dto.subscription.request.ConsumeUsageRequest;
import com.haunc0716.fithire.dto.subscription.response.CheckoutResponse;
import com.haunc0716.fithire.dto.subscription.response.ConsumeUsageResponse;
import com.haunc0716.fithire.dto.subscription.response.EntitlementResponse;
import com.haunc0716.fithire.dto.subscription.response.MySubscriptionSnapshotResponse;
import com.haunc0716.fithire.dto.subscription.response.PaymentResponse;
import com.haunc0716.fithire.dto.subscription.response.SubscriptionPlanResponse;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.service.PaymentService;
import com.haunc0716.fithire.service.SubscriptionService;
import com.haunc0716.fithire.service.UsageTrackingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
@Tag(name = "API Gói dịch vụ", description = "API cho bảng giá, đăng ký gói, mô phỏng thanh toán và theo dõi hạn mức.")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final PaymentService paymentService;
    private final UsageTrackingService usageTrackingService;

    @GetMapping("/plans")
    @Operation(summary = "Lấy danh sách gói đang hoạt động", description = "API công khai để FE hiển thị trang bảng giá.")
    public ResponseEntity<List<SubscriptionPlanResponse>> getPlans() {
        return ResponseEntity.ok(subscriptionService.getActivePlans());
    }

    @PostMapping("/checkout")
    @Operation(summary = "Đăng ký gói", description = "Tạo đăng ký gói cho người dùng và bản ghi thanh toán theo luồng phase 2.")
    public ResponseEntity<CheckoutResponse> checkout(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody CheckoutRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(subscriptionService.checkout(principal.userId(), request));
    }

    @GetMapping("/me")
    @Operation(summary = "Lấy gói dịch vụ của tôi", description = "Lấy danh sách gói đã mua và lịch sử thanh toán của người dùng.")
    public ResponseEntity<MySubscriptionSnapshotResponse> getMySubscriptions(
            @AuthenticationPrincipal AuthUserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        subscriptionService.expireOutdatedSubscriptions(principal.userId());
        return ResponseEntity.ok(subscriptionService.getMySubscriptions(principal.userId()));
    }

    @PostMapping("/payments/{paymentId}/success")
    @Operation(summary = "Mô phỏng thanh toán thành công", description = "Người dùng tự mô phỏng SUCCESS cho payment PENDING của chính mình.")
    public ResponseEntity<PaymentResponse> simulateSuccess(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable Long paymentId
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(paymentService.markSuccessByOwner(principal.userId(), paymentId));
    }

    @PostMapping("/payments/{paymentId}/failed")
    @Operation(summary = "Mô phỏng thanh toán thất bại", description = "Người dùng tự mô phỏng FAILED cho payment PENDING của chính mình.")
    public ResponseEntity<PaymentResponse> simulateFailed(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable Long paymentId
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(paymentService.markFailedByOwner(principal.userId(), paymentId));
    }

    @GetMapping("/me/entitlements")
    @Operation(summary = "Lấy quyền sử dụng hiện tại", description = "Tổng hợp hạn mức từ các gói dịch vụ đang active.")
    public ResponseEntity<EntitlementResponse> getEntitlements(
            @AuthenticationPrincipal AuthUserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        subscriptionService.expireOutdatedSubscriptions(principal.userId());
        return ResponseEntity.ok(usageTrackingService.getEntitlements(principal.userId()));
    }

    @PostMapping("/usage/consume")
    @Operation(summary = "Trừ lượt sử dụng tính năng", description = "Ghi nhận usage khi người dùng sử dụng tính năng có hạn mức.")
    public ResponseEntity<ConsumeUsageResponse> consumeUsage(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody ConsumeUsageRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        subscriptionService.expireOutdatedSubscriptions(principal.userId());
        return ResponseEntity.ok(usageTrackingService.consume(principal.userId(), request));
    }
}
