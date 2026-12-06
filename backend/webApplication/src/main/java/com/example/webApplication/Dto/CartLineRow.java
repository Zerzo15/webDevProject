package com.example.webApplication.Dto;

/** Mot dong trong gio, kem du lieu bien the. */
public interface CartLineRow extends CartProductRow {
    long getItemId();
    int getQuantity();
}
