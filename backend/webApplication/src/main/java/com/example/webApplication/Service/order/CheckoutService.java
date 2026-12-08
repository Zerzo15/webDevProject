package com.example.webApplication.Service.order;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.CartItemResponse;
import com.example.webApplication.Dto.CartResponse;
import com.example.webApplication.Dto.CheckoutPreviewResponse;
import com.example.webApplication.Exception.InsufficientStockException;
import com.example.webApplication.Exception.InvalidCartRequestException;
import com.example.webApplication.Exception.ProductUnavailableException;
import com.example.webApplication.Service.CartService;
import com.example.webApplication.Service.UserService;

/** Xem truoc don hang tu gio. Gia va ton kho lay tu server, khong nhan tu client. */
@Service
public class CheckoutService {

    private final CartService cartService;
    private final UserService userService;
    private final OrderPricingService pricingService;

    public CheckoutService(CartService cartService, UserService userService,
                           OrderPricingService pricingService) {
        this.cartService = cartService;
        this.userService = userService;
        this.pricingService = pricingService;
    }

    @Transactional(readOnly = true)
    public CheckoutPreviewResponse preview(String email, String voucherCode) {
        CartResponse cart = cartService.getCart(email);
        if (cart.items().isEmpty()) {
            throw new InvalidCartRequestException("Cart is empty");
        }
        cart.items().forEach(CheckoutService::requireBuyable);

        OrderPricing pricing = pricingService.price(
            userService.getByEmail(email).getId(), cart.subtotal(), voucherCode);
        return CheckoutPreviewResponse.from(cart.items(), pricing);
    }

    /** Mot mon khong mua duoc thi bao loi, khong am tham bo ra khoi don. */
    private static void requireBuyable(CartItemResponse item) {
        switch (item.status()) {
            case AVAILABLE -> { }
            case DISCONTINUED -> throw new ProductUnavailableException(item.variantId());
            case OUT_OF_STOCK, INSUFFICIENT_STOCK ->
                throw new InsufficientStockException(item.variantId(), item.quantity());
        }
    }
}
