package com.example.webApplication.Dto;

public enum CartItemStatus {
    AVAILABLE,
    /** Kho con it hon so luong trong gio. */
    INSUFFICIENT_STOCK,
    OUT_OF_STOCK,
    /** San pham ngung ban hoac da xoa mem. */
    DISCONTINUED
}
