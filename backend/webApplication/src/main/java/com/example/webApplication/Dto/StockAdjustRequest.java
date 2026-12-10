package com.example.webApplication.Dto;

import java.math.BigDecimal;

/** delta duong la cong, am la bot. Nhan BigDecimal: kieu Integer se lang le cat 1.5 thanh 1. */
public record StockAdjustRequest(BigDecimal delta, String reason) {
}
