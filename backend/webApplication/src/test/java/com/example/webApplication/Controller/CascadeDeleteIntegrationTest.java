package com.example.webApplication.Controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Exception.CatalogConflictException;
import com.example.webApplication.Repository.UserRepo;
import com.example.webApplication.Service.AdminUserService;
import com.example.webApplication.Service.ProductService;

/**
 * Checks the ON DELETE rules of the schema for the two permanent-delete flows
 * that touch the most tables: purging a product and hard-deleting a user.
 */
@SpringBootTest
@ActiveProfiles("test")
class CascadeDeleteIntegrationTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private AdminUserService adminUserService;

    @Autowired
    private UserRepo userRepo;

    @Autowired
    private JdbcTemplate jdbc;

    private Long userId;
    private Long productId;
    private Long tagId;

    @AfterEach
    void cleanUp() {
        // Order matters: orders reference variants without cascade.
        if (userId != null) {
            jdbc.update("DELETE FROM users WHERE id = ?", userId);
        }
        if (productId != null) {
            jdbc.update("DELETE FROM products WHERE id = ?", productId);
        }
        if (tagId != null) {
            jdbc.update("DELETE FROM tags WHERE id = ?", tagId);
        }
    }

    @Test
    void purgeProductRemovesVariantsImagesTagsAndCartItems() {
        createDeletedProduct();
        long variantId = createVariant();
        createImage();
        createTagLink();
        long cartId = createUserWithCart();
        jdbc.update(
            "INSERT INTO cart_items (created_at, quantity, cart_id, product_variant_id) "
                + "VALUES (NOW(6), 1, ?, ?)", cartId, variantId);

        productService.purge(productId);

        assertThat(count("products", "id", productId)).isZero();
        assertThat(count("product_variants", "product_id", productId)).isZero();
        assertThat(count("product_images", "product_id", productId)).isZero();
        assertThat(count("product_tags", "product_id", productId)).isZero();
        assertThat(count("cart_items", "product_variant_id", variantId)).isZero();
        // The tag itself and the cart must survive.
        assertThat(count("tags", "id", tagId)).isEqualTo(1);
        assertThat(count("carts", "id", cartId)).isEqualTo(1);
    }

    @Test
    void purgeProductIsRejectedWhileAnOrderStillReferencesIt() {
        createDeletedProduct();
        long variantId = createVariant();
        createUserWithCart();
        long orderId = createOrder();
        jdbc.update(
            "INSERT INTO order_items (quantity, unit_price, order_id, product_variant_id) "
                + "VALUES (1, 100000, ?, ?)", orderId, variantId);

        assertThatThrownBy(() -> productService.purge(productId))
            .isInstanceOf(CatalogConflictException.class);

        assertThat(count("products", "id", productId)).isEqualTo(1);
        assertThat(count("product_variants", "product_id", productId)).isEqualTo(1);
    }

    @Test
    void hardDeleteUserRemovesOrderItemsHistoryAndReturnRequests() {
        createDeletedProduct();
        long variantId = createVariant();
        createUserWithCart();
        long orderId = createOrder();
        jdbc.update(
            "INSERT INTO order_items (quantity, unit_price, order_id, product_variant_id) "
                + "VALUES (1, 100000, ?, ?)", orderId, variantId);
        Long orderItemId = jdbc.queryForObject(
            "SELECT id FROM order_items WHERE order_id = ?", Long.class, orderId);
        jdbc.update(
            "INSERT INTO return_requests (reason, status, order_item_id) VALUES ('QA', 'PENDING', ?)",
            orderItemId);
        jdbc.update(
            "INSERT INTO order_status_history (changed_at, changed_by, to_status, order_id) "
                + "VALUES (NOW(6), 'system', 'PENDING_CONFIRMATION', ?)", orderId);

        adminUserService.softDelete(userId, "system");
        adminUserService.hardDelete(userId);

        assertThat(count("users", "id", userId)).isZero();
        assertThat(count("orders", "user_id", userId)).isZero();
        assertThat(count("order_items", "order_id", orderId)).isZero();
        assertThat(count("order_status_history", "order_id", orderId)).isZero();
        assertThat(count("return_requests", "order_item_id", orderItemId)).isZero();
        // The product and its variant belong to the shop, not the user.
        assertThat(count("product_variants", "id", variantId)).isEqualTo(1);
    }

    // --- fixtures ----------------------------------------------------------

    private void createDeletedProduct() {
        String slug = "it-cascade-" + UUID.randomUUID();
        jdbc.update(
            "INSERT INTO products (created_at, deleted_at, base_price, is_active, name, slug, weight_grams) "
                + "VALUES (NOW(6), NOW(6), 100000, 0, 'Cascade product', ?, 100)", slug);
        productId = jdbc.queryForObject(
            "SELECT id FROM products WHERE slug = ?", Long.class, slug);
    }

    private long createVariant() {
        jdbc.update(
            "INSERT INTO product_variants (color, size, stock_quantity, product_id, version) "
                + "VALUES ('Den', 'M', 5, ?, 0)", productId);
        return jdbc.queryForObject(
            "SELECT id FROM product_variants WHERE product_id = ?", Long.class, productId);
    }

    private void createImage() {
        jdbc.update(
            "INSERT INTO product_images (product_id, object_key, content_type, size_bytes, "
                + "is_primary, display_order, created_at) "
                + "VALUES (?, ?, 'image/png', 10, 1, 0, NOW(6))",
            productId, "it-cascade/" + UUID.randomUUID() + ".png");
    }

    private void createTagLink() {
        String slug = "it-cascade-tag-" + UUID.randomUUID();
        jdbc.update(
            "INSERT INTO tags (created_at, name, slug) VALUES (NOW(6), 'Cascade tag', ?)", slug);
        tagId = jdbc.queryForObject("SELECT id FROM tags WHERE slug = ?", Long.class, slug);
        jdbc.update("INSERT INTO product_tags (product_id, tag_id) VALUES (?, ?)", productId, tagId);
    }

    private long createUserWithCart() {
        User user = new User();
        user.setEmail("it-cascade-" + UUID.randomUUID() + "@example.test");
        user.setPhone("08" + String.format("%08d", Math.abs(System.nanoTime() % 100_000_000L)));
        user.setFullName("Cascade Customer");
        user.setPasswordHash("{noop}unused");
        user.setRole(UserRoleStatus.CUSTOMER);
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerified(true);
        userId = userRepo.saveAndFlush(user).getId();
        jdbc.update("INSERT INTO carts (created_at, user_id) VALUES (NOW(6), ?)", userId);
        return jdbc.queryForObject("SELECT id FROM carts WHERE user_id = ?", Long.class, userId);
    }

    private long createOrder() {
        jdbc.update(
            "INSERT INTO orders (status, user_id, created_at, shipping_address_text, "
                + "total_amount, discount_amount, payment_method, shipping_discount, shipping_fee) "
                + "VALUES ('PENDING_CONFIRMATION', ?, NOW(6), 'Test address', 0, 0, 'COD', 0, 0)",
            userId);
        return jdbc.queryForObject("SELECT id FROM orders WHERE user_id = ?", Long.class, userId);
    }

    private int count(String table, String column, Long value) {
        Integer n = jdbc.queryForObject(
            "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, value);
        return n == null ? 0 : n;
    }
}
