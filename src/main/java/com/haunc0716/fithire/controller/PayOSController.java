package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.service.PayOSService;
import com.haunc0716.fithire.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.payos.model.webhooks.Webhook;
import vn.payos.model.webhooks.WebhookData;


@RestController
@RequestMapping("/api/payments/payos")
@RequiredArgsConstructor
@Tag(name = "PayOS Webhook", description = "Endpoint xử lý webhook từ PayOS")
public class PayOSController {

    private final PayOSService payOSService;
    private final PaymentService paymentService;

    @PostMapping("/webhook")
    @Operation(summary = "Xử lý webhook từ PayOS", description = "Xác thực chữ ký và cập nhật trạng thái đơn hàng.")
    public ResponseEntity<?> handleWebhook(@RequestBody Webhook webhookBody) {
        try {
            WebhookData data = payOSService.getPayOS().webhooks().verify(webhookBody);






            paymentService.handlePayosWebhook(data);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
