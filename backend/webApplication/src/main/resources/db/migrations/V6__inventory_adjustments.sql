-- V6__inventory_adjustments.sql

-- Inventory: history of manual stock changes by staff/admin
CREATE TABLE inventory_adjustments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_variant_id BIGINT NOT NULL,
    delta INT NOT NULL,
    quantity_after INT NOT NULL,
    reason VARCHAR(255) NOT NULL,

    -- Cot audit cua Auditable.java
    created_at DATETIME(6) NOT NULL,
    created_by VARCHAR(100) DEFAULT NULL,
    updated_at DATETIME(6) DEFAULT NULL,
    updated_by VARCHAR(100) DEFAULT NULL,
    deleted_at DATETIME(6) DEFAULT NULL,
    deleted_by VARCHAR(100) DEFAULT NULL,

    PRIMARY KEY (id),
    KEY idx_inventory_adjustments_variant_id (product_variant_id),

    CONSTRAINT fk_inventory_adjustments_variant
        FOREIGN KEY (product_variant_id)
        REFERENCES product_variants(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_inventory_adjustments_delta
        CHECK (delta <> 0),

    CONSTRAINT chk_inventory_adjustments_quantity_after
        CHECK (quantity_after >= 0)
);
