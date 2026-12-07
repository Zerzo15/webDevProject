package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.util.List;

/** subtotal chi cong cac mon AVAILABLE, tuc la mua duoc ngay. */
public record CartResponse(List<CartItemResponse> items, BigDecimal subtotal) {
}
