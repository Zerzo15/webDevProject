package com.example.webApplication.Service.order;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Tai khoan nhan tien chuyen khoan, doc tu bien moi truong (khong ghi cung trong code).
 * Thieu ma ngan hang (BIN) hoac so tai khoan thi tat tinh nang chuyen khoan.
 */
@Component
public class BankTransferConfig {

    private final String bin;
    private final String accountNo;
    private final String accountName;
    private final String bankName;

    public BankTransferConfig(
            @Value("${app.payment.bank.bin:}") String bin,
            @Value("${app.payment.bank.account-no:}") String accountNo,
            @Value("${app.payment.bank.account-name:}") String accountName,
            @Value("${app.payment.bank.name:}") String bankName) {
        this.bin = bin.trim();
        this.accountNo = accountNo.trim();
        this.accountName = accountName.trim();
        this.bankName = bankName.trim();
    }

    public boolean enabled() {
        return !bin.isEmpty() && !accountNo.isEmpty();
    }

    public String bin() { return bin; }
    public String accountNo() { return accountNo; }
    public String accountName() { return accountName; }
    public String bankName() { return bankName; }
}
