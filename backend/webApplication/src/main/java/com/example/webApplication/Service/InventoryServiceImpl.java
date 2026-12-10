package com.example.webApplication.Service;

import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Exception.InsufficientStockException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.ProductVariantRepo;

import jakarta.persistence.EntityManager;

/**
 * @Transactional mac dinh la REQUIRED: dung chung giao dich voi nguoi goi,
 * nen dat hang loi giua chung thi ton kho cung duoc rollback.
 */
@Service
@Transactional
public class InventoryServiceImpl implements InventoryService {

    private final ProductVariantRepo variantRepo;
    private final EntityManager entityManager;

    public InventoryServiceImpl(ProductVariantRepo variantRepo, EntityManager entityManager) {
        this.variantRepo = variantRepo;
        this.entityManager = entityManager;
    }

    @Override
    public void decrease(long variantId, int quantity) {
        requirePositive(quantity);
        if (variantRepo.decreaseStock(variantId, quantity) == 0) {
            // 0 dong bi sua: hoac khong co bien the, hoac khong du hang
            requireExists(variantId);
            throw new InsufficientStockException(variantId, quantity);
        }
        reload(variantId);
    }

    @Override
    public void restore(long variantId, int quantity) {
        requirePositive(quantity);
        if (variantRepo.increaseStock(variantId, quantity) == 0) {
            throw notFound(variantId);
        }
        reload(variantId);
    }

    @Override
    public void initStock(long variantId, int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
        if (variantRepo.setStock(variantId, quantity) == 0) {
            throw notFound(variantId);
        }
        reload(variantId);
    }

    @Override
    public int adjust(long variantId, int delta) {
        if (variantRepo.adjustStock(variantId, delta) == 0) {
            requireExists(variantId);
            throw new InsufficientStockException(variantId, -delta);
        }
        reload(variantId);
        // Dong vua UPDATE con bi khoa den het giao dich, nen so doc duoc la cua chinh lan nay
        return variantRepo.findStock(variantId);
    }

    /**
     * Cau UPDATE di thang xuong database, doi tuong da tai truoc do van giu so cu.
     * Chi nap lai dung bien the nay; khong clear() vi se lam roi ca don hang cua nguoi goi.
     * Chua tai thi khong co so cu de lam moi. Khong duoc nap trong truong hop do: san pham
     * da xoa mem bi @SQLRestriction an, keo theo khong nap duoc bien the va rollback ca UPDATE.
     */
    private void reload(long variantId) {
        ProductVariant variant = entityManager.getReference(ProductVariant.class, variantId);
        if (Hibernate.isInitialized(variant)) {
            entityManager.refresh(variant);
        }
    }

    private void requireExists(long variantId) {
        if (!variantRepo.existsById(variantId)) {
            throw notFound(variantId);
        }
    }

    private static ResourceNotFoundException notFound(long variantId) {
        return new ResourceNotFoundException("Product variant " + variantId + " not found");
    }

    private static void requirePositive(int quantity) {
        // So am se bien "tru kho" thanh "cong kho"
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be greater than zero");
        }
    }
}
