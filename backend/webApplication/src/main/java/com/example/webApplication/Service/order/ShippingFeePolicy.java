package com.example.webApplication.Service.order;

import java.math.BigDecimal;

/** Cach tinh phi ship, tach rieng de sau nay doi ma khong dong den viec tinh don. */
public interface ShippingFeePolicy {

    BigDecimal feeFor(BigDecimal orderValue);
}
