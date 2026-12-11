package com.example.webApplication.Service.order;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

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
    public CheckoutPreviewResponse preview(String email, Long voucherId) {
        Quote quote = quote(email, voucherId);
        return CheckoutPreviewResponse.from(quote.items(), quote.pricing(), quote.fingerprint());
    }

    /** Bao gia tu gio hien tai. Xem truoc va dat hang dung chung de hai noi ra cung mot so. */
    Quote quote(String email, Long voucherId) {
        CartResponse cart = cartService.getCart(email);
        if (cart.items().isEmpty()) {
            throw new InvalidCartRequestException("Cart is empty");
        }
        cart.items().forEach(CheckoutService::requireBuyable);

        OrderPricing pricing = pricingService.price(
            userService.getByEmail(email).getId(), cart.subtotal(), voucherId);
        return new Quote(cart.items(), pricing, fingerprintOf(cart.items()));
    }

    record Quote(List<CartItemResponse> items, OrderPricing pricing, String fingerprint) {
    }

    /** Bam danh sach (variantId, quantity, unitPrice) de phat hien gio thay doi ke ca khi tong tien khong doi. */
    static String fingerprintOf(List<CartItemResponse> items) {
        String canonical = items.stream()
            .sorted(Comparator.comparingLong(CartItemResponse::variantId))
            .map(item -> item.variantId() + ":" + item.quantity() + ":"
                + item.unitPrice().stripTrailingZeros().toPlainString())
            .collect(Collectors.joining(";"));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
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
