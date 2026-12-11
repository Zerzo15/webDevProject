package com.example.webApplication.Dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Thong bao IPN cua Cong thanh toan SePay (chi giu cac truong dang dung). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SepayIpnRequest(
    @JsonProperty("notification_type") String notificationType,
    Order order,
    Transaction transaction
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Order(
        @JsonProperty("order_status") String orderStatus,
        @JsonProperty("order_invoice_number") String orderInvoiceNumber,
        @JsonProperty("order_amount") BigDecimal orderAmount
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Transaction(
        @JsonProperty("transaction_id") String transactionId,
        @JsonProperty("transaction_status") String transactionStatus,
        @JsonProperty("transaction_amount") BigDecimal transactionAmount
    ) {
    }
}
