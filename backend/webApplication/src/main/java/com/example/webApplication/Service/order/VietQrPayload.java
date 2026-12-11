package com.example.webApplication.Service.order;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

/**
 * Tao chuoi noi dung ma QR theo chuan VietQR (EMVCo) cho chuyen khoan nhanh NAPAS 247 vao tai khoan.
 * App ngan hang quet ma se tu dien so tien va noi dung.
 */
public final class VietQrPayload {

    private static final String NAPAS_AID = "A000000727";
    private static final String TO_ACCOUNT_SERVICE = "QRIBFTTA";

    private VietQrPayload() {
    }

    public static String build(String bankBin, String accountNo, BigDecimal amount, String content) {
        String account = field("00", bankBin) + field("01", accountNo);
        String merchant = field("00", NAPAS_AID) + field("01", account) + field("02", TO_ACCOUNT_SERVICE);

        StringBuilder payload = new StringBuilder()
            .append(field("00", "01"))
            .append(field("01", "12"))           // 12 = ma dung mot lan, co so tien
            .append(field("38", merchant))
            .append(field("53", "704"))          // VND
            .append(field("54", amount.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString()))
            .append(field("58", "VN"));
        if (content != null && !content.isBlank()) {
            payload.append(field("62", field("08", content)));
        }
        payload.append("6304");
        return payload + crc16(payload.toString());
    }

    private static String field(String id, String value) {
        return id + String.format("%02d", value.getBytes(StandardCharsets.UTF_8).length) + value;
    }

    /** CRC-16/CCITT-FALSE, 4 ky tu hex in hoa. */
    static String crc16(String text) {
        int crc = 0xFFFF;
        for (byte b : text.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }
}
