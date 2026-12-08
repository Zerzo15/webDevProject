package com.example.webApplication.Entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Mot lan chinh ton bang tay; ghi roi khong sua.
 * Chi giu id bien the: nap ca bien the se loi khi san pham da bi xoa mem.
 */
@Entity
@Table(name = "inventory_adjustments")
public class InventoryAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name = "product_variant_id", nullable = false, updatable = false)
    private long productVariantId;

    @Column(nullable = false, updatable = false)
    private int delta;

    @Column(name = "quantity_after", nullable = false, updatable = false)
    private int quantityAfter;

    @Column(nullable = false, updatable = false)
    private String reason;

    @Column(name = "created_by", nullable = false, updatable = false, length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected InventoryAdjustment() {}

    public InventoryAdjustment(long productVariantId, int delta, int quantityAfter,
                               String reason, String createdBy) {
        this.productVariantId = productVariantId;
        this.delta = delta;
        this.quantityAfter = quantityAfter;
        this.reason = reason;
        this.createdBy = createdBy;
    }

    public long getId() { return id; }
    public long getProductVariantId() { return productVariantId; }
    public int getDelta() { return delta; }
    public int getQuantityAfter() { return quantityAfter; }
    public String getReason() { return reason; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
