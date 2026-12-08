package com.example.webApplication.Entity;

public enum OrderStatus {
    PENDING_CONFIRMATION,
    AWAITING_PICKUP,
    SHIPPING,
    DELIVERED,
    COMPLETED,
    CANCELLED,
    /** Khach huy khi dang giao: hang dang quay ve, shop nhan lai thi moi CANCELLED. */
    RETURNING
}
