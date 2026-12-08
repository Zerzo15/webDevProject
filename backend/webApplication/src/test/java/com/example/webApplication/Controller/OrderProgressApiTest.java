package com.example.webApplication.Controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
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
import com.example.webApplication.Entity.User;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;
import com.example.webApplication.Repository.UserRepo;

/** Xac nhan, giao hang, "Da nhan": tren MySQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderProgressApiTest {

    private static final String STAFF = "staff@example.test";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepo userRepo;
    @Autowired private ProductRepo productRepo;
    @Autowired private ProductVariantRepo variantRepo;

    private final List<Long> userIds = new ArrayList<>();
    private Product product;
    private long shirt;
    private String an;
    private String binh;

    /** Mot bien the gia 150.000d, ton 5. */
    @BeforeEach
    void createData() {
        String unique = UUID.randomUUID().toString().replace("-", "");
        an = customer();
        binh = customer();

        Product newProduct = new Product();
        newProduct.setName("Ao thun kiem thu xu ly don");
        newProduct.setSlug("progress-test-" + unique);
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
        userIds.forEach(id -> jdbc.update("delete from users where id = ?", id));
        jdbc.update("delete from product_variants where product_id = ?", product.getId());
        jdbc.update("delete from products where id = ?", product.getId());
    }

    @Test
    void orderGoesFromPlacedToCompleted() throws Exception {
        long id = placedOrder();

        move(id, "AWAITING_PICKUP").andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("AWAITING_PICKUP"));
        ship(id, "  GHN123  ").andExpect(status().isOk())
            .andExpect(jsonPath("$.trackingCode").value("GHN123"));
        move(id, "DELIVERED").andExpect(status().isOk());

        confirm(an, id).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andExpect(jsonPath("$.trackingCode").value("GHN123"))
            .andExpect(jsonPath("$.history.length()").value(5));
        // Giao thanh cong thi kho giu nguyen so da tru
        assertThat(stock()).isEqualTo(4);
    }

    @Test
    void adminMayAlsoMoveOrders() throws Exception {
        long id = placedOrder();

        transition("admin@example.test", "ADMIN", id, "{\"to\":\"AWAITING_PICKUP\"}").andExpect(status().isOk());
    }

    @Test
    void skippingOrGoingBackIsConflict() throws Exception {
        long id = placedOrder();

        ship(id, "GHN123").andExpect(status().isConflict());
        move(id, "DELIVERED").andExpect(status().isConflict());
        assertThat(statusInDatabase(id)).isEqualTo("PENDING_CONFIRMATION");

        move(id, "AWAITING_PICKUP").andExpect(status().isOk());
        move(id, "AWAITING_PICKUP").andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"to\":\"CANCELLED\"}",
        "{\"to\":\"RETURNING\"}",
        "{\"to\":\"COMPLETED\"}",
        "{\"to\":\"PENDING_CONFIRMATION\"}",
        "{\"to\":\"BOGUS\"}",
    })
    void otherTargetsAreRejected(String body) throws Exception {
        long id = placedOrder();

        transition(STAFF, "STAFF", id, body).andExpect(status().isBadRequest());

        assertThat(statusInDatabase(id)).isEqualTo("PENDING_CONFIRMATION");
    }

    @Test
    void shippingNeedsATrackingCode() throws Exception {
        long id = placedOrder();
        move(id, "AWAITING_PICKUP").andExpect(status().isOk());

        move(id, "SHIPPING").andExpect(status().isBadRequest());
        ship(id, "   ").andExpect(status().isBadRequest());
        ship(id, "X".repeat(101)).andExpect(status().isBadRequest());

        assertThat(statusInDatabase(id)).isEqualTo("AWAITING_PICKUP");
        ship(id, "X".repeat(100)).andExpect(status().isOk());
    }

    @Test
    void onlyDeliveredOrdersCanBeConfirmedAndOnlyOnce() throws Exception {
        long id = placedOrder();
        confirm(an, id).andExpect(status().isConflict());
        deliver(id);

        assertThat(atTheSameTime(
            () -> statusOf(confirm(an, id)),
            () -> statusOf(confirm(an, id)))).containsExactly(200, 409);
    }

    @Test
    void permissionsAreEnforced() throws Exception {
        long id = placedOrder();
        deliver(id);

        confirm(binh, id).andExpect(status().isNotFound());
        transition(an, "CUSTOMER", id, "{\"to\":\"AWAITING_PICKUP\"}").andExpect(status().isForbidden());
        mvc.perform(post("/api/orders/" + id + "/confirm-received")
            .with(user(STAFF).roles("STAFF")).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/api/orders/" + id + "/confirm-received").with(user(an).roles("CUSTOMER")))
            .andExpect(status().isForbidden());
        move(Long.MAX_VALUE, "AWAITING_PICKUP").andExpect(status().isNotFound());

        assertThat(statusInDatabase(id)).isEqualTo("DELIVERED");
    }

    /**
     * Khach van huy duoc o AWAITING_PICKUP, nen Staff truoc thi ca hai thanh cong,
     * khach truoc thi Staff bi tu choi. Don luon ket thuc o CANCELLED va kho cong dung mot lan.
     */
    @RepeatedTest(5)
    void cancellingWhileStaffConfirmsReturnsStockOnce() throws Exception {
        long id = placedOrder();

        assertThat(atTheSameTime(
            () -> statusOf(cancel(an, id)),
            () -> statusOf(move(id, "AWAITING_PICKUP")))).isIn(List.of(200, 200), List.of(200, 409));

        assertThat(statusInDatabase(id)).isEqualTo("CANCELLED");
        assertThat(stock()).isEqualTo(5);
    }

    // ---------- ham tro giup ----------

    private String customer() {
        String unique = UUID.randomUUID().toString().replace("-", "");
        User newUser = new User();
        newUser.setEmail("progress-" + unique + "@example.test");
        newUser.setPhone(unique.substring(0, 20));
        newUser.setPasswordHash("not-used-in-this-test");
        newUser.setEmailVerified(true);
        userIds.add(userRepo.save(newUser).getId());
        return newUser.getEmail();
    }

    /** An dat 1 ao. */
    private long placedOrder() throws Exception {
        send(an, "CUSTOMER", "/api/cart/items", "{\"variantId\":" + shirt + ",\"quantity\":1}")
            .andExpect(status().isOk());
        String body = mvc.perform(post("/api/orders").with(user(an).roles("CUSTOMER")).with(csrf())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"recipientName\":\"An\",\"phone\":\"0901234567\","
                    + "\"address\":\"12 Le Loi\",\"expectedTotal\":180000}"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.substring(body.indexOf(':') + 1, body.indexOf(',')));
    }

    private ResultActions send(String email, String role, String url, String json) throws Exception {
        return mvc.perform(post(url).with(user(email).roles(role)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions transition(String email, String role, long id, String json) throws Exception {
        return send(email, role, "/api/admin/orders/" + id + "/transitions", json);
    }

    private ResultActions move(long id, String to) throws Exception {
        return transition(STAFF, "STAFF", id, "{\"to\":\"" + to + "\"}");
    }

    private ResultActions ship(long id, String trackingCode) throws Exception {
        return transition(STAFF, "STAFF", id,
            "{\"to\":\"SHIPPING\",\"trackingCode\":\"" + trackingCode + "\"}");
    }

    private void deliver(long id) throws Exception {
        move(id, "AWAITING_PICKUP").andExpect(status().isOk());
        ship(id, "GHN123").andExpect(status().isOk());
        move(id, "DELIVERED").andExpect(status().isOk());
    }

    private ResultActions confirm(String email, long id) throws Exception {
        return send(email, "CUSTOMER", "/api/orders/" + id + "/confirm-received", "");
    }

    private ResultActions cancel(String email, long id) throws Exception {
        return send(email, "CUSTOMER", "/api/orders/" + id + "/cancel", "{\"reasonCode\":\"CHANGED_MIND\"}");
    }

    private static int statusOf(ResultActions result) {
        return result.andReturn().getResponse().getStatus();
    }

    @SafeVarargs
    private static List<Integer> atTheSameTime(Callable<Integer>... calls) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(calls.length);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (Callable<Integer> call : calls) {
                results.add(pool.submit(() -> {
                    go.await();
                    return call.call();
                }));
            }
            go.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            statuses.sort(null);
            return statuses;
        } finally {
            pool.shutdown();
        }
    }

    private int stock() {
        return jdbc.queryForObject("select stock_quantity from product_variants where id = ?", Integer.class, shirt);
    }

    private String statusInDatabase(long orderId) {
        return jdbc.queryForObject("select status from orders where id = ?", String.class, orderId);
    }
}
