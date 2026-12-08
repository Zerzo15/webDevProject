-- V5__order_recipient_and_returning.sql

-- Thong tin nguoi nhan. Cho phep NULL o DB vi don cu khong co; service bat buoc khi dat moi.
ALTER TABLE orders
    ADD COLUMN recipient_name  VARCHAR(100) DEFAULT NULL,
    ADD COLUMN recipient_phone VARCHAR(20)  DEFAULT NULL,
    ADD COLUMN note            VARCHAR(500) DEFAULT NULL;

-- RETURNING: khach huy khi dang giao, hang dang quay ve shop, chua cong lai kho
ALTER TABLE orders
    MODIFY COLUMN status ENUM('PENDING_CONFIRMATION','AWAITING_PICKUP','SHIPPING','DELIVERED','COMPLETED','CANCELLED','RETURNING') NOT NULL;

ALTER TABLE order_status_history
    MODIFY COLUMN from_status ENUM('PENDING_CONFIRMATION','AWAITING_PICKUP','SHIPPING','DELIVERED','COMPLETED','CANCELLED','RETURNING') DEFAULT NULL,
    MODIFY COLUMN to_status   ENUM('PENDING_CONFIRMATION','AWAITING_PICKUP','SHIPPING','DELIVERED','COMPLETED','CANCELLED','RETURNING') NOT NULL;
