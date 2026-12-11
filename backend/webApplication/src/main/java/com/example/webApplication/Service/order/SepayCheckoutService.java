package com.example.webApplication.Service.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.SepayCheckoutResponse;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Exception.InvalidOrderRequestException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.OrderRepo;
import com.example.webApplication.Service.UserService;

/** Tao form thanh toan SePay da ky cho mot don chuyen khoan chua thanh toan. */
@Service
public class SepayCheckoutService {

    private final OrderRepo orderRepo;
    private final UserService userService;
    private final SepayGatewayConfig config;

    public SepayCheckoutService(OrderRepo orderRepo, UserService userService, SepayGatewayConfig config) {
        this.orderRepo = orderRepo;
        this.userService = userService;
        this.config = config;
    }

    /** Ma hoa don gui SePay; IPN gui lai de doi chieu don. */
    static String invoiceNumber(long orderId) {
        return "WELO" + orderId;
    }

    @Transactional(readOnly = true)
    public SepayCheckoutResponse checkout(String email, long orderId) {
        if (!config.enabled()) {
            throw new InvalidOrderRequestException("Online payment is not configured");
        }
        long userId = userService.getByEmail(email).getId();
        Order order = orderRepo.findByIdAndUser_Id(orderId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (!PaymentMethods.BANK_TRANSFER.equals(order.getPaymentMethod())) {
            throw new InvalidOrderRequestException("This order is not paid online");
        }
        if (PaymentMethods.PAID.equals(order.getPaymentStatus())) {
            throw new InvalidOrderRequestException("This order is already paid");
        }
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.RETURNING) {
            throw new InvalidOrderRequestException("A cancelled order cannot be paid");
        }
        String back = config.returnBaseUrl() + "/orders/" + order.getId();
        // Thu tu chen khoa la thu tu ky (SePay canh bao doi cho se sai chu ky).
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("merchant", config.merchantId());
        fields.put("currency", "VND");
        fields.put("order_amount", order.getTotalAmount().setScale(0, RoundingMode.HALF_UP).toPlainString());
        fields.put("operation", "PURCHASE");
        fields.put("order_description", "Thanh toan don hang " + invoiceNumber(order.getId()));
        fields.put("order_invoice_number", invoiceNumber(order.getId()));
        fields.put("success_url", back + "?payment=success");
        fields.put("error_url", back + "?payment=error");
        fields.put("cancel_url", back + "?payment=cancel");
        fields.put("signature", sign(fields));
        return new SepayCheckoutResponse(config.checkoutUrl(), fields);
    }

    /** HMAC-SHA256 (base64) cua "ten=gia tri" noi bang dau phay, theo thu tu cac truong. */
    String sign(Map<String, String> fields) {
        StringBuilder message = new StringBuilder();
        for (Map.Entry<String, String> field : fields.entrySet()) {
            if (message.length() > 0) {
                message.append(',');
            }
            message.append(field.getKey()).append('=').append(field.getValue());
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(config.secretKey().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return java.util.Base64.getEncoder()
                .encodeToString(mac.doFinal(message.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("Cannot sign SePay checkout", e);
        }
    }
}
