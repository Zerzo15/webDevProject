package com.example.webApplication.Dto;

/** Chi tiet don cho Staff/Admin: them email nguoi dat, lich su co nguoi thao tac. */
public record AdminOrderResponse(String customerEmail, OrderResponse order) {
}
