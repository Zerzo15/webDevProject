package com.example.webApplication.Dto;

import com.example.webApplication.Entity.OrderStatus;

/** trackingCode chi bat buoc khi chuyen sang SHIPPING. */
public record TransitionRequest(OrderStatus to, String trackingCode) {
}
