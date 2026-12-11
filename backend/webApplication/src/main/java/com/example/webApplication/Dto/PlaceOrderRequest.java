package com.example.webApplication.Dto;

import java.math.BigDecimal;

/**
 * expectedTotal la tong tien khach dang nhin thay. Server tu tinh lai gia;
 * so nay chi de phat hien gia da doi sau khi xem truoc.
 */
public record PlaceOrderRequest(
    String recipientName,
    String phone,
    String address,
    String note,
    Long voucherId,
    BigDecimal expectedTotal,
    /** COD hoac BANK_TRANSFER; bo trong thi coi la COD. */
    String paymentMethod
) {
}
