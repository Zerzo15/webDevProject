package com.example.webApplication.Repository;

import java.math.BigDecimal;

/** Du lieu cua mot bien the ma gio hang can, doc ca khi san pham da xoa mem. */
public interface CartProductView {
    long getVariantId();
    long getProductId();
    String getProductName();
    String getSize();
    String getColor();
    BigDecimal getUnitPrice();
    int getStock();
    /** 1: con ban; 0: ngung ban hoac da xoa mem. */
    int getOnSale();
}
