package com.example.webApplication.Service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Exception.InsufficientStockException;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;

/**
 * Chay tren MySQL that. KHONG dat @Transactional len lop test:
 * cac luong khac se khong thay du lieu chua commit.
 */
@SpringBootTest
@ActiveProfiles("test")
class InventoryConcurrencyTest {

    @Autowired private InventoryService inventory;
    @Autowired private ProductRepo productRepo;
    @Autowired private ProductVariantRepo variantRepo;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbc;

    private Product product;
    private long variantId;

    @BeforeEach
    void createVariantWithFiveItems() {
        Product newProduct = new Product();
        newProduct.setName("Ao thun kiem thu ton kho");
        newProduct.setSlug("inventory-test-" + UUID.randomUUID());
        newProduct.setBasePrice(new BigDecimal("150000"));
        product = productRepo.save(newProduct);

        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        variant.setSize("M");
        variant.setColor("Den");
        variant.setStockQuantity(5);
        variantId = variantRepo.save(variant).getId();
    }

    /** Chi xoa du lieu do test nay tao ra. */
    @AfterEach
    void cleanUp() {
        variantRepo.deleteById(variantId);
        productRepo.delete(product);
    }

    @Test
    void fiftyBuyersForFiveItemsSellsExactlyFive() throws Exception {
        int buyers = 50;
        ExecutorService pool = Executors.newFixedThreadPool(buyers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (int i = 0; i < buyers; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        inventory.decrease(variantId, 1);
                        return true;
                    } catch (InsufficientStockException outOfStock) {
                        return false;
                    }
                }));
            }
            start.countDown();

            int sold = 0;
            for (Future<Boolean> result : results) {
                // get() nem lai moi loi khac, vi du deadlock hoac het ket noi
                if (result.get(60, TimeUnit.SECONDS)) {
                    sold++;
                }
            }

            assertEquals(5, sold);
            assertEquals(0, current().getStockQuantity());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void decreaseAndRestoreBumpVersion() {
        long before = current().getVersion();

        inventory.decrease(variantId, 3);
        inventory.restore(variantId, 1);

        assertEquals(3, current().getStockQuantity());
        assertEquals(before + 2, current().getVersion());
    }

    @Test
    void askingMoreThanAvailableChangesNothing() {
        assertThrows(InsufficientStockException.class, () -> inventory.decrease(variantId, 6));

        assertEquals(5, current().getStockQuantity());
    }

    @Test
    void initStockReplacesQuantity() {
        inventory.initStock(variantId, 20);

        assertEquals(20, current().getStockQuantity());
    }

    @Test
    void failureInCallerTransactionRollsStockBack() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            inventory.decrease(variantId, 2);
            throw new IllegalStateException("order failed");
        }));

        assertEquals(5, current().getStockQuantity());
    }

    @Test
    void alreadyLoadedVariantSeesNewStock() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        transaction.executeWithoutResult(status -> {
            ProductVariant loaded = current();
            inventory.decrease(variantId, 2);
            assertEquals(3, loaded.getStockQuantity());
        });
    }

    /** Huy don co san pham da xoa mem van phai tra duoc kho. */
    @Test
    void restoreWorksWhenProductIsSoftDeleted() {
        jdbc.update("update products set deleted_at = now(6) where id = ?", product.getId());
        try {
            inventory.restore(variantId, 2);

            // Doc bang SQL: findById khong thay bien the cua san pham da xoa mem
            assertEquals(7, jdbc.queryForObject(
                "select stock_quantity from product_variants where id = ?", Integer.class, variantId));
        } finally {
            // Bo xoa mem de cleanUp xoa duoc binh thuong
            jdbc.update("update products set deleted_at = null where id = ?", product.getId());
        }
    }

    private ProductVariant current() {
        return variantRepo.findById(variantId).orElseThrow();
    }
}
