package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.subscription.response.PaymentResponse;
import com.haunc0716.fithire.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/payments")
@RequiredArgsConstructor
@Tag(name = "API Quản trị Thanh toán", description = "Các API quản trị để chuyển trạng thái thanh toán thủ công.")
public class AdminPaymentController {

    private final PaymentService paymentService;

    @PostMapping("/{paymentId}/success")
    @Operation(summary = "Đánh dấu thanh toán thành công", description = "ADMIN chuyển payment từ PENDING sang SUCCESS.")
    public ResponseEntity<PaymentResponse> markSuccess(@PathVariable Long paymentId) {
        return ResponseEntity.ok(paymentService.markSuccessByAdmin(paymentId));
    }

    @PostMapping("/{paymentId}/failed")
    @Operation(summary = "Đánh dấu thanh toán thất bại", description = "ADMIN chuyển payment từ PENDING sang FAILED.")
    public ResponseEntity<PaymentResponse> markFailed(@PathVariable Long paymentId) {
        return ResponseEntity.ok(paymentService.markFailedByAdmin(paymentId));
    }
}
