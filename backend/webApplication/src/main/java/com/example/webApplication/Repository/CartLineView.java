package com.example.webApplication.Repository;

/** Mot dong trong gio, kem du lieu bien the. */
public interface CartLineView extends CartProductView {
    long getItemId();
    int getQuantity();
}
