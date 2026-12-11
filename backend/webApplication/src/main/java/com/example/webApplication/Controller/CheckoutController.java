package com.example.webApplication.Controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.CheckoutPreviewRequest;
import com.example.webApplication.Dto.CheckoutPreviewResponse;
import com.example.webApplication.Service.order.BankTransferConfig;
import com.example.webApplication.Service.order.CheckoutService;
import com.example.webApplication.Service.order.FlatShippingFeePolicy;
import com.example.webApplication.Service.order.PaymentMethods;

@RestController
@RequestMapping("/api/checkout")
@PreAuthorize("hasRole('CUSTOMER')")
public class CheckoutController {

    private final CheckoutService checkoutService;
    private final BankTransferConfig bankTransfer;
    private final FlatShippingFeePolicy shippingPolicy;

    public CheckoutController(CheckoutService checkoutService, BankTransferConfig bankTransfer,
                              FlatShippingFeePolicy shippingPolicy) {
        this.checkoutService = checkoutService;
        this.bankTransfer = bankTransfer;
        this.shippingPolicy = shippingPolicy;
    }

    public record ShippingPolicyResponse(BigDecimal flatFee, BigDecimal freeThreshold) {
    }

    /** Chinh sach phi ship cong khai cho banner cua hang. */
    @GetMapping("/shipping-policy")
    @PreAuthorize("permitAll()")
    public ShippingPolicyResponse shippingPolicy() {
        return new ShippingPolicyResponse(shippingPolicy.flatFee(), shippingPolicy.freeThreshold());
    }

    /** Cach thanh toan dang mo: chuyen khoan chi co khi da cau hinh tai khoan nhan tien. */
    @GetMapping("/payment-methods")
    public List<String> paymentMethods() {
        return bankTransfer.enabled()
            ? List.of(PaymentMethods.COD, PaymentMethods.BANK_TRANSFER)
            : List.of(PaymentMethods.COD);
    }

    @PostMapping("/preview")
    public CheckoutPreviewResponse preview(Authentication authentication,
                                           @RequestBody(required = false) CheckoutPreviewRequest request) {
        return checkoutService.preview(authentication.getName(),
            request == null ? null : request.voucherId());
    }
}
