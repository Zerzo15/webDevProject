package com.example.webApplication.Controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;
import com.example.webApplication.Repository.UserRepo;

/** Xem truoc don hang: goi that qua bo loc bao mat, tren MySQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CheckoutPreviewApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepo userRepo;
    @Autowired private ProductRepo productRepo;
    @Autowired private ProductVariantRepo variantRepo;

    private User buyer;
    private long productId;
    private long variantId;
    private String code;
    private Long currentVoucherId;

    /** San pham 150.000d, ton 3. */
    @BeforeEach
    void createData() {
        String unique = UUID.randomUUID().toString().replace("-", "");
        code = "P" + unique.substring(0, 7).toUpperCase();

        User newUser = new User();
        newUser.setEmail("checkout-" + unique + "@example.test");
        newUser.setPhone(unique.substring(0, 20));
        newUser.setPasswordHash("not-used-in-this-test");
        newUser.setEmailVerified(true);
        buyer = userRepo.save(newUser);

        Product product = new Product();
        product.setName("Ao thun kiem thu dat hang");
        product.setSlug("checkout-test-" + unique);
        product.setBasePrice(new BigDecimal("150000"));
        productId = productRepo.save(product).getId();

        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        variant.setSize("M");
        variant.setColor("Den");
        variant.setStockQuantity(3);
        variantId = variantRepo.save(variant).getId();
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from users where id = ?", buyer.getId());
        jdbc.update("delete from vouchers where code = ?", code);
        jdbc.update("delete from product_variants where id = ?", variantId);
        jdbc.update("delete from products where id = ?", productId);
    }

    @Test
    void previewWithoutVoucherUsesServerPrices() throws Exception {
        addToCart(2);

        preview("{}")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].variantId").value(variantId))
            .andExpect(jsonPath("$.items[0].lineTotal").value(300000.0))
            .andExpect(jsonPath("$.subtotal").value(300000.0))
            .andExpect(jsonPath("$.shippingFee").value(30000))
            .andExpect(jsonPath("$.discountAmount").value(0))
            .andExpect(jsonPath("$.total").value(330000.0))
            .andExpect(jsonPath("$.cartFingerprint").isNotEmpty());
    }

    @Test
    void claimedVoucherIsAppliedById() throws Exception {
        addToCart(2);
        claim(voucher("0", Duration.ofDays(30)));

        preview(withVoucher(currentVoucherId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.voucherCode").value(code))
            .andExpect(jsonPath("$.discountAmount").value(30000))
            .andExpect(jsonPath("$.total").value(300000.0));
    }

    @Test
    void vouchersWithTheSameCodeAreToldApartById() throws Exception {
        addToCart(2);
        long tenPercent = voucher("0", Duration.ofDays(30));
        jdbc.update("""
            insert into vouchers (created_at, code, type, discount_value, min_order_amount,
                                  start_date, end_date, usage_limit, used_count, is_active)
            values (now(6), ?, 'PERCENT', 20, 0, ?, ?, 10, 0, true)
            """, code, at(Duration.ofDays(-1)), at(Duration.ofDays(30)));
        long twentyPercent = jdbc.queryForObject(
            "select max(id) from vouchers where code = ?", Long.class, code);
        claim(tenPercent);
        claim(twentyPercent);

        preview(withVoucher(tenPercent))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.voucherId").value(tenPercent))
            .andExpect(jsonPath("$.voucherCode").value(code))
            .andExpect(jsonPath("$.discountAmount").value(30000));
        preview(withVoucher(twentyPercent))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.voucherId").value(twentyPercent))
            .andExpect(jsonPath("$.discountAmount").value(60000));
    }

    @Test
    void previewChangesNothing() throws Exception {
        addToCart(2);
        long voucherId = voucher("0", Duration.ofDays(30));
        claim(voucherId);

        preview(withVoucher(currentVoucherId)).andExpect(status().isOk());
        preview(withVoucher(currentVoucherId)).andExpect(status().isOk());

        assertThat(number("select stock_quantity from product_variants where id = ?", variantId)).isEqualTo(3);
        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isZero();
        assertThat(number("select count(*) from user_vouchers where voucher_id = ? and used_at is null",
            voucherId)).isEqualTo(1);
        assertThat(number("select quantity from cart_items where product_variant_id = ?", variantId)).isEqualTo(2);
    }

    @Test
    void unclaimedOrAlreadyUsedVoucherIsConflict() throws Exception {
        addToCart(1);
        long voucherId = voucher("0", Duration.ofDays(30));

        preview(withVoucher(currentVoucherId))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("VOUCHER_NOT_CLAIMED"));

        claim(voucherId);
        jdbc.update("update user_vouchers set used_at = now(6) where voucher_id = ?", voucherId);
        preview(withVoucher(currentVoucherId))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("VOUCHER_NOT_CLAIMED"));
    }

    @Test
    void expiredVoucherAndSmallOrderAreConflicts() throws Exception {
        addToCart(1);
        long voucherId = voucher("200000", Duration.ofDays(30));
        claim(voucherId);

        preview(withVoucher(currentVoucherId))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("VOUCHER_MIN_ORDER_NOT_MET"));

        jdbc.update("update vouchers set start_date = ?, end_date = ? where id = ?",
            at(Duration.ofDays(-30)), at(Duration.ofDays(-2)), voucherId);
        preview(withVoucher(currentVoucherId))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("VOUCHER_EXPIRED"));
    }

    @Test
    void unknownCodeIsNotFound() throws Exception {
        addToCart(1);

        preview(withVoucher(999_999_999L)).andExpect(status().isNotFound());
    }

    @Test
    void emptyCartIsBadRequest() throws Exception {
        preview("{}").andExpect(status().isBadRequest());
    }

    @Test
    void stockThatDroppedAfterAddingIsConflict() throws Exception {
        addToCart(3);
        jdbc.update("update product_variants set stock_quantity = 2 where id = ?", variantId);
        preview("{}").andExpect(status().isConflict());

        jdbc.update("update product_variants set stock_quantity = 0 where id = ?", variantId);
        preview("{}").andExpect(status().isConflict());
    }

    @Test
    void discontinuedProductIsConflict() throws Exception {
        addToCart(1);
        jdbc.update("update products set deleted_at = now(6) where id = ?", productId);

        preview("{}").andExpect(status().isConflict());
    }

    @Test
    void onlyCustomersWithCsrfTokenCanPreview() throws Exception {
        mvc.perform(post("/api/checkout/preview").with(user("admin@example.test").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/checkout/preview").with(user(buyer.getEmail()).roles("CUSTOMER"))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden());
    }

    // ---------- ham tro giup ----------

    private ResultActions asBuyer(String url, String json) throws Exception {
        return mvc.perform(post(url).with(user(buyer.getEmail()).roles("CUSTOMER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions preview(String json) throws Exception {
        return asBuyer("/api/checkout/preview", json);
    }

    private static String withVoucher(Long voucherId) {
        return "{\"voucherId\":" + voucherId + "}";
    }

    private void addToCart(int quantity) throws Exception {
        asBuyer("/api/cart/items", "{\"variantId\":" + variantId + ",\"quantity\":" + quantity + "}")
            .andExpect(status().isOk());
    }

    private void claim(long voucherId) throws Exception {
        asBuyer("/api/vouchers/" + voucherId + "/claim", "").andExpect(status().isCreated());
    }

    /** Voucher giam 10%. */
    private long voucher(String minOrder, Duration endsIn) {
        jdbc.update("""
            insert into vouchers (created_at, code, type, discount_value, min_order_amount,
                                  start_date, end_date, usage_limit, used_count, is_active)
            values (now(6), ?, 'PERCENT', 10, ?, ?, ?, 10, 0, true)
            """, code, minOrder, at(Duration.ofDays(-1)), at(endsIn));
        currentVoucherId = jdbc.queryForObject("select id from vouchers where code = ?", Long.class, code);
        return currentVoucherId;
    }

    private static Timestamp at(Duration fromNow) {
        return Timestamp.from(Instant.now().plus(fromNow));
    }

    private int number(String sql, long id) {
        return jdbc.queryForObject(sql, Integer.class, id);
    }
}
