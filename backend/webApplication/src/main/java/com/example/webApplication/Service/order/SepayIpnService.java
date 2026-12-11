package com.example.webApplication.Service.order;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.SepayIpnRequest;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Repository.OrderRepo;

/** Nhan IPN ORDER_PAID tu Cong thanh toan SePay va danh dau don da thanh toan. */
@Service
public class SepayIpnService {

    private static final Logger log = LoggerFactory.getLogger(SepayIpnService.class);
    private static final Pattern INVOICE = Pattern.compile("^WELO(\\d{1,12})$", Pattern.CASE_INSENSITIVE);

    private final OrderRepo orderRepo;
    private final SepayGatewayConfig config;
    private final SepayWebhookService payments;

    public SepayIpnService(OrderRepo orderRepo, SepayGatewayConfig config, SepayWebhookService payments) {
        this.orderRepo = orderRepo;
        this.config = config;
        this.payments = payments;
    }

    /**
     * SePay gui header "X-Secret-Key". Chap nhan khoa IPN rieng hoac Secret Key cua cong
     * (SePay co the gui mot trong hai); chua cau hinh khoa nao thi tu choi het.
     */
    public boolean authorized(String secretHeader) {
        if (secretHeader == null) {
            return false;
        }
        byte[] given = secretHeader.trim().getBytes(StandardCharsets.UTF_8);
        return matches(given, config.ipnSecret()) | matches(given, config.secretKey());
    }

    private static boolean matches(byte[] given, String expected) {
        return !expected.isEmpty() && MessageDigest.isEqual(given, expected.getBytes(StandardCharsets.UTF_8));
    }

    /** Tra ve true khi thong bao lam don chuyen sang da thanh toan. */
    @Transactional
    public boolean handle(SepayIpnRequest request) {
        if (!"ORDER_PAID".equals(request.notificationType()) || request.order() == null
            || request.order().orderInvoiceNumber() == null || request.order().orderAmount() == null) {
            return false;
        }
        if (!"CAPTURED".equalsIgnoreCase(request.order().orderStatus())) {
            log.info("SePay IPN: order {} has status {}, ignored", request.order().orderInvoiceNumber(),
                request.order().orderStatus());
            return false;
        }
        Matcher matcher = INVOICE.matcher(request.order().orderInvoiceNumber().trim());
        if (!matcher.matches()) {
            log.info("SePay IPN: unknown invoice {}, ignored", request.order().orderInvoiceNumber());
            return false;
        }
        Order order = orderRepo.findById(Long.parseLong(matcher.group(1))).orElse(null);
        if (order == null || !PaymentMethods.BANK_TRANSFER.equals(order.getPaymentMethod())) {
            log.info("SePay IPN: invoice {} matches no online order, ignored", request.order().orderInvoiceNumber());
            return false;
        }
        String txId = request.transaction() == null ? "?" : request.transaction().transactionId();
        return payments.markPaidIfDue(order, request.order().orderAmount(), "SePay gateway " + txId);
    }
}
