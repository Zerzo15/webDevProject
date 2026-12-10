package com.example.webApplication.Controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;

/** Chinh ton kho va lich su: tren MySQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminInventoryApiTest {

    private static final String STAFF = "staff@example.test";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ProductRepo productRepo;
    @Autowired private ProductVariantRepo variantRepo;

    private Product product;
    private long shirt;

    /** Mot bien the ton 5. */
    @BeforeEach
    void createData() {
        Product newProduct = new Product();
        newProduct.setName("Ao thun kiem thu chinh ton");
        newProduct.setSlug("inventory-test-" + UUID.randomUUID().toString().replace("-", ""));
        newProduct.setBasePrice(new BigDecimal("150000"));
        product = productRepo.save(newProduct);

        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        variant.setSize("M");
        variant.setColor("Den");
        variant.setStockQuantity(5);
        shirt = variantRepo.save(variant).getId();
    }

    @AfterEach
    void cleanUp() {
        // Lich su chinh ton bi xoa theo bien the
        jdbc.update("delete from product_variants where product_id = ?", product.getId());
        jdbc.update("delete from products where id = ?", product.getId());
    }

    @Test
    void addingAndRemovingStockIsRecordedNewestFirst() throws Exception {
        adjust(shirt, 3, "  Nhap them  ").andExpect(status().isCreated())
            .andExpect(jsonPath("$.quantityAfter").value(8))
            .andExpect(jsonPath("$.reason").value("Nhap them"));
        send("admin@example.test", "ADMIN", shirt, "{\"delta\":-2,\"reason\":\"Ao bi rach\"}")
            .andExpect(status().isCreated());

        assertThat(stock()).isEqualTo(6);
        history(shirt).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].delta").value(-2))
            .andExpect(jsonPath("$.content[0].quantityAfter").value(6))
            .andExpect(jsonPath("$.content[0].createdBy").value("admin@example.test"))
            .andExpect(jsonPath("$.content[1].delta").value(3))
            .andExpect(jsonPath("$.content[1].createdBy").value(STAFF));
    }

    @Test
    void removingMoreThanInStockChangesNothing() throws Exception {
        adjust(shirt, -6, "Kiem kho").andExpect(status().isConflict());

        assertThat(stock()).isEqualTo(5);
        assertThat(historyRows()).isZero();
        adjust(shirt, -5, "Kiem kho").andExpect(status().isCreated())
            .andExpect(jsonPath("$.quantityAfter").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"reason\":\"x\"}",
        "{\"delta\":0,\"reason\":\"x\"}",
        "{\"delta\":100001,\"reason\":\"x\"}",
        "{\"delta\":-100001,\"reason\":\"x\"}",
        "{\"delta\":1.5,\"reason\":\"x\"}",
        "{\"delta\":\"abc\",\"reason\":\"x\"}",
        "{\"delta\":1}",
        "{\"delta\":1,\"reason\":\"   \"}",
    })
    void badRequestIsRejected(String body) throws Exception {
        send(STAFF, "STAFF", shirt, body).andExpect(status().isBadRequest());

        assertThat(stock()).isEqualTo(5);
        assertThat(historyRows()).isZero();
    }

    @Test
    void reasonLongerThanTheColumnIsRejected() throws Exception {
        adjust(shirt, 1, "x".repeat(256)).andExpect(status().isBadRequest());
        adjust(shirt, 1, "x".repeat(255)).andExpect(status().isCreated());
    }

    @Test
    void unknownVariantAndCustomersAreRejected() throws Exception {
        adjust(Long.MAX_VALUE, 1, "x").andExpect(status().isNotFound());
        history(Long.MAX_VALUE).andExpect(status().isNotFound());

        send("an@example.test", "CUSTOMER", shirt, "{\"delta\":1,\"reason\":\"x\"}")
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/inventory/" + shirt + "/adjustments")
            .with(user("an@example.test").roles("CUSTOMER"))).andExpect(status().isForbidden());
        assertThat(stock()).isEqualTo(5);
    }

    @Test
    void stockOfADeletedProductCanStillBeAdjusted() throws Exception {
        jdbc.update("update products set deleted_at = now(6) where id = ?", product.getId());

        adjust(shirt, -1, "Thu hoi").andExpect(status().isCreated());

        history(shirt).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        assertThat(stock()).isEqualTo(4);
    }

    @Test
    void twentyPeopleTakingOneFromFiveOnlyFiveSucceed() throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(20);
        List<Integer> statuses = new ArrayList<>();
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                results.add(pool.submit(() -> {
                    go.await();
                    return adjust(shirt, -1, "Cung luc").andReturn().getResponse().getStatus();
                }));
            }
            go.countDown();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
        } finally {
            pool.shutdown();
        }

        assertThat(Collections.frequency(statuses, 201)).isEqualTo(5);
        assertThat(Collections.frequency(statuses, 409)).isEqualTo(15);
        assertThat(stock()).isZero();
        // Moi lan thanh cong ghi dung so ton cua minh
        assertThat(jdbc.queryForList(
            "select quantity_after from inventory_adjustments where product_variant_id = ?", Integer.class, shirt))
            .containsExactlyInAnyOrder(0, 1, 2, 3, 4);
    }

    // ---------- ham tro giup ----------

    private ResultActions send(String email, String role, long variantId, String json) throws Exception {
        return mvc.perform(post("/api/admin/inventory/" + variantId + "/adjust")
            .with(user(email).roles(role)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions adjust(long variantId, int delta, String reason) throws Exception {
        return send(STAFF, "STAFF", variantId, "{\"delta\":" + delta + ",\"reason\":\"" + reason + "\"}");
    }

    private ResultActions history(long variantId) throws Exception {
        return mvc.perform(get("/api/admin/inventory/" + variantId + "/adjustments")
            .with(user(STAFF).roles("STAFF")));
    }

    private int stock() {
        return jdbc.queryForObject("select stock_quantity from product_variants where id = ?", Integer.class, shirt);
    }

    private int historyRows() {
        return jdbc.queryForObject(
            "select count(*) from inventory_adjustments where product_variant_id = ?", Integer.class, shirt);
    }
}
