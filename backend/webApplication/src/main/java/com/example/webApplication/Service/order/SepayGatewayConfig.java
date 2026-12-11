package com.example.webApplication.Service.order;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Khoa Cong thanh toan SePay (khac voi webhook ngan hang), doc tu bien moi truong.
 * Thieu merchant id hoac secret key thi tat tinh nang thanh toan online.
 */
@Component
public class SepayGatewayConfig {

    private final String merchantId;
    private final String secretKey;
    private final String ipnSecret;
    private final String checkoutUrl;
    private final String returnBaseUrl;

    public SepayGatewayConfig(
            @Value("${app.payment.sepay-gateway.merchant-id:}") String merchantId,
            @Value("${app.payment.sepay-gateway.secret-key:}") String secretKey,
            @Value("${app.payment.sepay-gateway.ipn-secret:}") String ipnSecret,
            @Value("${app.payment.sepay-gateway.checkout-url:https://pay-sandbox.sepay.vn/v1/checkout/init}") String checkoutUrl,
            @Value("${app.payment.sepay-gateway.return-base-url:http://localhost:5173}") String returnBaseUrl) {
        this.merchantId = merchantId.trim();
        this.secretKey = secretKey.trim();
        this.ipnSecret = ipnSecret.trim();
        this.checkoutUrl = checkoutUrl.trim();
        this.returnBaseUrl = returnBaseUrl.trim().replaceAll("/+$", "");
    }

    public boolean enabled() {
        return !merchantId.isEmpty() && !secretKey.isEmpty();
    }

    public String merchantId() { return merchantId; }
    public String secretKey() { return secretKey; }
    public String ipnSecret() { return ipnSecret; }
    public String checkoutUrl() { return checkoutUrl; }
    public String returnBaseUrl() { return returnBaseUrl; }
}
