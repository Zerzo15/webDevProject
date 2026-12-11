-- Thanh toan chuyen khoan: don co trang thai thanh toan rieng, nhan vien xac nhan khi da nhan tien.
-- Don cu (COD) giu UNPAID vi tien thu khi giao hang.
ALTER TABLE orders
    ADD COLUMN payment_status VARCHAR(20) NOT NULL DEFAULT 'UNPAID',
    ADD COLUMN paid_at DATETIME(6) NULL,
    ADD COLUMN paid_by VARCHAR(150) NULL;
