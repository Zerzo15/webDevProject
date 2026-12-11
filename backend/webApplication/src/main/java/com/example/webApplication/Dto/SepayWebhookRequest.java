package com.example.webApplication.Dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Thong bao bien dong so du cua SePay (chi giu cac truong dang dung). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SepayWebhookRequest(
    Long id,
    String accountNumber,
    String code,
    String content,
    String transferType,
    BigDecimal transferAmount,
    String referenceCode
) {
}
