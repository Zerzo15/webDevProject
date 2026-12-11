package com.example.webApplication.Dto;

import java.util.Map;

/** Frontend POST cac truong nay (da ky) len action de chuyen khach sang trang thanh toan SePay. */
public record SepayCheckoutResponse(String action, Map<String, String> fields) {
}
