package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.common.response.PagedResponse;
import com.haunc0716.fithire.dto.subscription.response.PaymentResponse;
import com.haunc0716.fithire.enums.PaymentStatus;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "API Thanh toán", description = "API lịch sử thanh toán của người dùng hiện tại.")
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/me")
    @Operation(
            summary = "Lấy lịch sử thanh toán của tôi",
            description = "Hỗ trợ phân trang, filter theo status/fromDate/toDate và sort."
    )
    public ResponseEntity<PagedResponse<PaymentResponse>> getMyPayments(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(paymentService.getMyPaymentHistory(
                principal.userId(),
                status,
                fromDate,
                toDate,
                page,
                size,
                sortBy,
                sortDirection
        ));
    }

    @GetMapping("/me/summary")
    @Operation(
            summary = "Lấy thống kê tổng quan thanh toán của tôi",
            description = "Trả về tổng số giao dịch, thành công, chờ xử lý, đã hủy và tổng tiền."
    )
    public ResponseEntity<com.haunc0716.fithire.dto.subscription.response.PaymentSummaryResponse> getMyPaymentSummary(
            @AuthenticationPrincipal AuthUserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(paymentService.getPaymentSummaryForUser(principal.userId()));
    }

    @PostMapping("/{paymentId}/report")
    @Operation(
            summary = "Báo cáo vấn đề thanh toán",
            description = "Dùng khi đã thanh toán thành công nhưng hệ thống chưa cập nhật."
    )
    public ResponseEntity<PaymentResponse> reportPayment(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable Long paymentId
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(paymentService.reportPayment(principal.userId(), paymentId));
    }

    @GetMapping("/{paymentId}")
    @Operation(
            summary = "Lấy thông tin thanh toán theo ID",
            description = "Dùng để kiểm tra trạng thái thanh toán."
    )
    public ResponseEntity<PaymentResponse> getPaymentById(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable Long paymentId
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(paymentService.getPaymentByIdForOwner(principal.userId(), paymentId));
    }

    @GetMapping("/by-order-code")
    @Operation(
            summary = "Lay thong tin thanh toan theo orderCode (ma PayOS tra ve tren returnUrl)",
            description = "Dung cho trang PayOSReturnPage phia FE de poll trang thai thuc te sau khi user thanh toan."
    )
    public ResponseEntity<PaymentResponse> getPaymentByOrderCode(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @RequestParam Long orderCode
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(paymentService.getPaymentByOrderCodeForOwner(principal.userId(), orderCode));
    }

    @PostMapping("/{paymentId}/cancel")
    @Operation(
            summary = "Hủy giao dịch đang chờ theo paymentId",
            description = "Dùng khi người dùng bấm hủy/thoát luồng thanh toán."
    )
    public ResponseEntity<PaymentResponse> cancelPendingPayment(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable Long paymentId
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(paymentService.cancelPendingByOwner(principal.userId(), paymentId));
    }

    @PostMapping("/cancel/by-order-code")
    @Operation(
            summary = "Hủy giao dịch đang chờ theo orderCode",
            description = "Dùng cho callback cancel-url từ PayOS khi chỉ có orderCode."
    )
    public ResponseEntity<PaymentResponse> cancelPendingPaymentByOrderCode(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @RequestParam Long orderCode
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(paymentService.cancelPendingByOrderCodeForOwner(principal.userId(), orderCode));
    }
}

