package com.example.webApplication.Dto;

import java.math.BigDecimal;
import java.util.List;

/** Cac gia tri co that de dung bo loc san pham: size, mau va khoang gia cua san pham dang ban. */
public record FilterOptionsResponse(
    List<String> sizes,
    List<String> colors,
    BigDecimal minPrice,
    BigDecimal maxPrice
) {
}
