package com.example.webApplication.Dto;

/** reasonCode bat buoc, lay tu GET /api/orders/cancel-reasons; note bat buoc khi chon ly do khac. */
public record CancelOrderRequest(String reasonCode, String note) {
}
