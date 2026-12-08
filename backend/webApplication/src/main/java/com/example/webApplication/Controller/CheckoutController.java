package com.example.webApplication.Controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.CheckoutPreviewRequest;
import com.example.webApplication.Dto.CheckoutPreviewResponse;
import com.example.webApplication.Service.order.CheckoutService;

@RestController
@RequestMapping("/api/checkout")
@PreAuthorize("hasRole('CUSTOMER')")
public class CheckoutController {

    private final CheckoutService checkoutService;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping("/preview")
    public CheckoutPreviewResponse preview(Authentication authentication,
                                           @RequestBody(required = false) CheckoutPreviewRequest request) {
        return checkoutService.preview(authentication.getName(),
            request == null ? null : request.voucherCode());
    }
}
