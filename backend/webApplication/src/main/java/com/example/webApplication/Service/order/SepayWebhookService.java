package com.example.webApplication.Service.order;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.SepayWebhookRequest;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Repository.OrderRepo;

/**
 * Nhan thong bao "tien da vao tai khoan" tu SePay va tu danh dau don la da thanh toan.
 * Chi tin thong bao co khoa API dung; doi chieu ma don (WELO<id>) va so tien.
 */
@Service
public class SepayWebhookService {

    private static final Logger log = LoggerFactory.getLogger(SepayWebhookService.class);
    private static final Pattern ORDER_CODE = Pattern.compile("WELO(\\d{1,12})", Pattern.CASE_INSENSITIVE);
    private static final String PREFIX = "Apikey ";

    private final OrderRepo orderRepo;
    private final BankTransferConfig bank;
    private final String apiKey;

    public SepayWebhookService(OrderRepo orderRepo, BankTransferConfig bank,
                               @Value("${app.payment.sepay.api-key:}") String apiKey) {
        this.orderRepo = orderRepo;
        this.bank = bank;
        this.apiKey = apiKey.trim();
    }

    /** Header dang "Authorization: Apikey <khoa>"; chua cau hinh khoa thi tu choi het. */
    public boolean authorized(String authorizationHeader) {
        if (apiKey.isEmpty() || authorizationHeader == null || !authorizationHeader.startsWith(PREFIX)) {
            return false;
        }
        byte[] given = authorizationHeader.substring(PREFIX.length()).trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(given, apiKey.getBytes(StandardCharsets.UTF_8));
    }

    static Optional<Long> orderIdFrom(SepayWebhookRequest request) {
        for (String text : new String[] {request.code(), request.content()}) {
            if (text == null) {
                continue;
            }
            Matcher matcher = ORDER_CODE.matcher(text);
            if (matcher.find()) {
                return Optional.of(Long.parseLong(matcher.group(1)));
            }
        }
        return Optional.empty();
    }

    /** Tra ve true khi thong bao lam don chuyen sang da thanh toan. */
    @Transactional
    public boolean handle(SepayWebhookRequest request) {
        if (!"in".equalsIgnoreCase(request.transferType()) || request.transferAmount() == null) {
            return false;
        }
        if (bank.enabled() && request.accountNumber() != null
            && !bank.accountNo().equals(request.accountNumber().trim())) {
            log.warn("SePay: transaction {} is for another account, ignored", request.id());
            return false;
        }
        Optional<Long> orderId = orderIdFrom(request);
        if (orderId.isEmpty()) {
            log.info("SePay: transaction {} has no order code, ignored", request.id());
            return false;
        }
        Order order = orderRepo.findById(orderId.get()).orElse(null);
        if (order == null || !PaymentMethods.BANK_TRANSFER.equals(order.getPaymentMethod())) {
            log.info("SePay: transaction {} matches no bank transfer order, ignored", request.id());
            return false;
        }
        return markPaidIfDue(order, request.transferAmount(), "SePay #" + request.id());
    }

    /** Dung chung cho webhook ngan hang va IPN cong thanh toan; true khi don vua chuyen sang da thanh toan. */
    public boolean markPaidIfDue(Order order, BigDecimal paidAmount, String paidBy) {
        if (PaymentMethods.PAID.equals(order.getPaymentStatus())) {
            return false;
        }
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.RETURNING) {
            log.warn("{} paid cancelled order {}, needs a manual refund", paidBy, order.getId());
            return false;
        }
        BigDecimal total = order.getTotalAmount();
        if (paidAmount.compareTo(total) < 0) {
            log.warn("{} paid {} but order {} needs {}", paidBy, paidAmount, order.getId(), total);
            return false;
        }
        order.setPaymentStatus(PaymentMethods.PAID);
        order.setPaidAt(Instant.now());
        order.setPaidBy(paidBy);
        orderRepo.save(order);
        return true;
    }
}
