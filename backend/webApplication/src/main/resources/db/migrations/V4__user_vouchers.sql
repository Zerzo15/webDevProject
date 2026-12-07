-- V4__user_vouchers.sql
-- Vi voucher: khach bam "Nhan" thi kho giam 1 va khach co mot phieu rieng.

-- So phieu da phat; kho con lai = usage_limit - claimed_count
ALTER TABLE vouchers
    ADD COLUMN claimed_count INT NOT NULL DEFAULT 0;

ALTER TABLE vouchers
    ADD CONSTRAINT chk_vouchers_claimed CHECK (claimed_count <= usage_limit);

CREATE TABLE user_vouchers (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    voucher_id BIGINT      NOT NULL,
    claimed_at DATETIME(6) NOT NULL,
    used_at    DATETIME(6) DEFAULT NULL, -- NULL = chua dung
    PRIMARY KEY (id),
    -- Moi nguoi chi nhan mot phieu cho moi voucher, ke ca khi bam hai lan cung luc
    UNIQUE KEY uk_user_vouchers_user_voucher (user_id, voucher_id),
    KEY idx_user_vouchers_voucher (voucher_id),
    CONSTRAINT fk_user_vouchers_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_vouchers_voucher FOREIGN KEY (voucher_id) REFERENCES vouchers (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
