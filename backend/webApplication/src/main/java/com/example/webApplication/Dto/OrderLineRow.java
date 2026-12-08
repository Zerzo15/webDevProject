package com.example.webApplication.Dto;

import java.math.BigDecimal;

/** Mot dong don doc bang SQL thuan. */
public interface OrderLineRow {
    long getVariantId();
    String getProductName();
    String getSize();
    String getColor();
    BigDecimal getUnitPrice();
    int getQuantity();
}
