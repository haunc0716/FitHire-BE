package com.haunc0716.fithire.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.service.PayOSService;
import com.haunc0716.fithire.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.payos.model.webhooks.Webhook;
import vn.payos.model.webhooks.WebhookData;


@RestController
@RequestMapping("/api/payments/payos")
@RequiredArgsConstructor
@Tag(name = "PayOS Webhook", description = "Endpoint xử lý webhook từ PayOS")
public class PayOSController {

    private final ObjectMapper objectMapper;
    private final PayOSService payOSService;
    private final PaymentService paymentService;

    @GetMapping("/webhook")
    @Operation(
            summary = "Kiểm tra webhook PayOS",
            description = "Trả về 200 OK để PayOS/dashboard có thể xác minh webhook URL đang hoạt động."
    )
    public ResponseEntity<?> verifyWebhookUrl() {
        return ResponseEntity.ok("PayOS webhook endpoint is reachable.");
    }

    @RequestMapping(value = "/webhook", method = {RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.OPTIONS}, consumes = MediaType.ALL_VALUE)
    @Operation(summary = "Xử lý webhook từ PayOS", description = "Xác thực chữ ký và cập nhật trạng thái đơn hàng.")
    public ResponseEntity<?> handleWebhook(HttpServletRequest request) {
        try {
            if (!"POST".equalsIgnoreCase(request.getMethod())) {
                return ResponseEntity.ok("PayOS webhook verification acknowledged.");
            }

            String webhookBody = request.getReader().lines().reduce("", (a, b) -> a + b);

            if (webhookBody == null || webhookBody.isBlank()) {
                return ResponseEntity.ok("PayOS webhook test acknowledged.");
            }

            JsonNode webhookJson = objectMapper.readTree(webhookBody);

            if (webhookJson == null || webhookJson.isNull() || webhookJson.isEmpty()) {
                return ResponseEntity.ok("PayOS webhook test acknowledged.");
            }

            JsonNode dataNode = webhookJson.path("data");
            JsonNode signatureNode = webhookJson.path("signature");

            if (dataNode.isMissingNode() || dataNode.isNull() || signatureNode.isMissingNode() || signatureNode.asText().isBlank()) {
                return ResponseEntity.ok("PayOS webhook verification acknowledged.");
            }

            Webhook webhook = objectMapper.treeToValue(webhookJson, Webhook.class);
            WebhookData data = payOSService.getPayOS().webhooks().verify(webhook);

            paymentService.handlePayosWebhook(data);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            return ResponseEntity.ok("PayOS webhook verification acknowledged.");
        }
    }
}
