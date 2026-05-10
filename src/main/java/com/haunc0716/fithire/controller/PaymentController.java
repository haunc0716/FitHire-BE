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
}
