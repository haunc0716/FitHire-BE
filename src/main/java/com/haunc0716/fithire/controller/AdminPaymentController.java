package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.common.response.PagedResponse;
import com.haunc0716.fithire.dto.subscription.response.PaymentResponse;
import com.haunc0716.fithire.enums.PaymentStatus;
import com.haunc0716.fithire.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/payments")
@RequiredArgsConstructor
@Tag(name = "API Quản trị Thanh toán", description = "Các API quản trị để xem lịch sử và chuyển trạng thái thanh toán thủ công.")
public class AdminPaymentController {

    private final PaymentService paymentService;

    @GetMapping
    @Operation(
            summary = "Lấy lịch sử thanh toán (ADMIN)",
            description = "Hỗ trợ phân trang, filter theo status/fromDate/toDate và sort."
    )
    public ResponseEntity<PagedResponse<PaymentResponse>> getPayments(
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection
    ) {
        return ResponseEntity.ok(paymentService.getAdminPaymentHistory(
                status,
                fromDate,
                toDate,
                page,
                size,
                sortBy,
                sortDirection
        ));
    }

    @GetMapping("/{paymentId}")
    @Operation(summary = "Lấy chi tiết thanh toán (ADMIN)")
    public ResponseEntity<PaymentResponse> getPaymentDetail(@PathVariable Long paymentId) {
        return ResponseEntity.ok(paymentService.getPaymentDetailForAdmin(paymentId));
    }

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
