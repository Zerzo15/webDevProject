package com.example.webApplication.Controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.SepayWebhookRequest;
import com.example.webApplication.Service.order.SepayWebhookService;

/** SePay goi vao day khi co tien vao tai khoan; xac thuc bang khoa API, khong dung dang nhap. */
@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private final SepayWebhookService sepay;

    public PaymentWebhookController(SepayWebhookService sepay) {
        this.sepay = sepay;
    }

    @PostMapping("/sepay-webhook")
    public ResponseEntity<Map<String, Object>> sepay(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody SepayWebhookRequest request) {
        if (!sepay.authorized(authorization)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false));
        }
        // Luon tra 200 khi khoa dung de SePay khong gui lai mai mot giao dich khong khop don nao.
        return ResponseEntity.ok(Map.of("success", true, "matched", sepay.handle(request)));
    }
}
