package com.example.webApplication.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.webApplication.Entity.InventoryAdjustment;

public interface InventoryAdjustmentRepo extends JpaRepository<InventoryAdjustment, Long> {

    Page<InventoryAdjustment> findByProductVariantId(long productVariantId, Pageable pageable);
}
