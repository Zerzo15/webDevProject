package com.example.webApplication.Dto;

import com.example.webApplication.Entity.OrderStatus;

/** trackingCode bat buoc khi sang SHIPPING; reasonCode bat buoc khi sang CANCELLED hoac RETURNING. */
public record TransitionRequest(OrderStatus to, String trackingCode, String reasonCode, String note) {
}
