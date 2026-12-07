package com.example.webApplication.Controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.AddCartItemRequest;
import com.example.webApplication.Dto.CartResponse;
import com.example.webApplication.Dto.UpdateCartItemRequest;
import com.example.webApplication.Service.CartService;

/** Moi API deu tra ve ca gio hang moi nhat, giao dien khong phai goi them. */
@RestController
@RequestMapping("/api/cart")
@PreAuthorize("hasRole('CUSTOMER')")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse getCart(Authentication authentication) {
        return cartService.getCart(authentication.getName());
    }

    @PostMapping("/items")
    public CartResponse addItem(Authentication authentication, @RequestBody AddCartItemRequest request) {
        return cartService.addItem(authentication.getName(), request.variantId(), request.quantity());
    }

    @PutMapping("/items/{itemId}")
    public CartResponse updateItem(Authentication authentication, @PathVariable long itemId,
                                   @RequestBody UpdateCartItemRequest request) {
        return cartService.updateItem(authentication.getName(), itemId, request.quantity());
    }

    @DeleteMapping("/items/{itemId}")
    public CartResponse removeItem(Authentication authentication, @PathVariable long itemId) {
        return cartService.removeItem(authentication.getName(), itemId);
    }
}
