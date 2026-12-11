package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.example.webApplication.Service.order.VietQrPayload;

class VietQrPayloadTest {

    @Test
    void containsBankAccountAmountAndContent() {
        String payload = VietQrPayload.build("970415", "1234567890", new BigDecimal("89000.00"), "WELO128");

        assertThat(payload)
            .startsWith("000201010212")
            .contains("0006970415")
            .contains("01101234567890")
            .contains("QRIBFTTA")
            .contains("5303704")
            .contains("540589000")
            .contains("5802VN")
            .contains("0807WELO128");
    }

    @Test
    void endsWithAValidCrc() {
        String payload = VietQrPayload.build("970415", "1234567890", new BigDecimal("89000"), "WELO1");

        String body = payload.substring(0, payload.length() - 4);
        assertThat(body).endsWith("6304");
        // CRC-16/CCITT-FALSE cua "123456789" la 29B1: dung de kiem tra thuat toan
        assertThat(crcOf("123456789")).isEqualTo("29B1");
        assertThat(payload.substring(payload.length() - 4)).isEqualTo(crcOf(body));
    }

    private static String crcOf(String text) {
        try {
            var method = VietQrPayload.class.getDeclaredMethod("crc16", String.class);
            method.setAccessible(true);
            return (String) method.invoke(null, text);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
