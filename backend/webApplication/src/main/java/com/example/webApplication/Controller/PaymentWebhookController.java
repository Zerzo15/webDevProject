package com.example.webApplication.Controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.SepayIpnRequest;
import com.example.webApplication.Dto.SepayWebhookRequest;
import com.example.webApplication.Service.order.SepayIpnService;
import com.example.webApplication.Service.order.SepayWebhookService;

/** SePay goi vao day khi co tien vao tai khoan; xac thuc bang khoa API, khong dung dang nhap. */
@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private final SepayWebhookService sepay;
    private final SepayIpnService ipn;

    public PaymentWebhookController(SepayWebhookService sepay, SepayIpnService ipn) {
        this.sepay = sepay;
        this.ipn = ipn;
    }

    /** IPN cua Cong thanh toan SePay: xac thuc bang header X-Secret-Key, phai tra 200 khi nhan duoc. */
    @PostMapping("/sepay-ipn")
    public ResponseEntity<Map<String, Object>> sepayIpn(
            @RequestHeader(value = "X-Secret-Key", required = false) String secret,
            @RequestBody SepayIpnRequest request) {
        if (!ipn.authorized(secret)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false));
        }
        ipn.handle(request);
        return ResponseEntity.ok(Map.of("success", true));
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
