package com.example.webApplication.Controller;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

import tools.jackson.databind.ObjectMapper;

/** SePay goi vao day khi co tien vao tai khoan; xac thuc bang khoa API, khong dung dang nhap. */
@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private static final Logger log = LoggerFactory.getLogger(PaymentWebhookController.class);

    private final SepayWebhookService sepay;
    private final SepayIpnService ipn;
    private final ObjectMapper mapper;

    public PaymentWebhookController(SepayWebhookService sepay, SepayIpnService ipn, ObjectMapper mapper) {
        this.sepay = sepay;
        this.ipn = ipn;
        this.mapper = mapper;
    }

    /**
     * IPN cua Cong thanh toan SePay: xac thuc bang header X-Secret-Key, phai tra 200 khi nhan duoc.
     * Nhan body dang chuoi (moi Content-Type) roi tu doc JSON, de goi test hay goi that deu khong bi
     * Spring tu choi (415/400) truoc khi toi duoc day.
     */
    @PostMapping("/sepay-ipn")
    public ResponseEntity<Map<String, Object>> sepayIpn(
            @RequestHeader(value = "X-Secret-Key", required = false) String secret,
            @RequestHeader(value = "Content-Type", required = false) String contentType,
            @RequestBody(required = false) String body) {
        boolean authorized = ipn.authorized(secret);
        log.info("SePay IPN: contentType={}, secretHeaderPresent={}, authorized={}, bodyLength={}",
            contentType, secret != null, authorized, body == null ? 0 : body.length());
        if (!authorized) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false));
        }
        if (body != null && !body.isBlank()) {
            try {
                ipn.handle(mapper.readValue(body, SepayIpnRequest.class));
            } catch (RuntimeException e) {
                // Da xac thuc dung khoa nhung noi dung la: ghi log, van tra 200 de SePay khong gui lai mai.
                log.warn("SePay IPN: body could not be processed: {}", e.getMessage());
            }
        }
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
