package com.example.webApplication.Controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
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
import com.example.webApplication.Entity.User;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;
import com.example.webApplication.Repository.UserRepo;

/**
 * Danh sach va chi tiet don cua Staff/Admin: tren MySQL that.
 * Database test dung chung, nen moi ca deu loc theo email hoac ma don tu tao.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminOrderListApiTest {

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
        newProduct.setName("Ao thun kiem thu danh sach don");
        newProduct.setSlug("admin-list-test-" + unique);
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
    void listsOneCustomersOrdersNewestFirst() throws Exception {
        long first = placedOrder();
        long second = placedOrder();

        list("keyword", an).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].id").value(second))
            .andExpect(jsonPath("$.content[1].id").value(first))
            .andExpect(jsonPath("$.content[0].customerEmail").value(an))
            .andExpect(jsonPath("$.content[0].recipientName").value("An"))
            .andExpect(jsonPath("$.content[0].total").value(180000))
            .andExpect(jsonPath("$.content[0].itemCount").value(1));
        list("keyword", binh).andExpect(jsonPath("$.totalElements").value(0));
        list("keyword", an, "sort", "id,asc").andExpect(jsonPath("$.content[0].id").value(first));
    }

    @Test
    void keywordMatchesOrderIdOrPartOfEmail() throws Exception {
        long id = placedOrder();

        list("keyword", String.valueOf(id), "sort", "id,desc", "size", "100")
            .andExpect(jsonPath("$.content[?(@.id == " + id + ")]").isNotEmpty());
        list("keyword", "  " + an.substring(0, 30).toUpperCase() + " ")
            .andExpect(jsonPath("$.totalElements").value(1));
        // _ la chu thuong, khong phai ky tu dai dien
        list("keyword", "_" + an.substring(1)).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void eachFilterNarrowsTheList() throws Exception {
        placedOrder();
        String past = Instant.now().minusSeconds(3600).toString();
        String future = Instant.now().plusSeconds(3600).toString();

        expectCount(1, "status", "PENDING_CONFIRMATION");
        expectCount(0, "status", "SHIPPING");
        expectCount(1, "from", past, "to", future);
        expectCount(0, "from", future);
        expectCount(0, "to", past);
        expectCount(1, "minTotal", "180000", "maxTotal", "180000");
        expectCount(0, "minTotal", "180001");
        expectCount(0, "maxTotal", "179999");
        expectCount(1, "paymentMethod", "COD");
        expectCount(0, "paymentMethod", "MOMO");
        expectCount(0, "status", "PENDING_CONFIRMATION", "minTotal", "200000");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "sort=idempotencyKey,asc",
        "sort=user.email,asc",
        "size=1000",
        "status=BOGUS",
        "from=yesterday",
        "minTotal=abc",
        "from=2026-12-02T00:00:00Z&to=2026-12-01T00:00:00Z",
        "minTotal=200000&maxTotal=100000",
    })
    void badQueryIsRejected(String query) throws Exception {
        mvc.perform(get("/api/admin/orders?" + query).with(user("staff@example.test").roles("STAFF")))
            .andExpect(status().isBadRequest());
    }

    @Test
    void detailShowsWhoChangedTheOrderButCustomerDoesNot() throws Exception {
        long id = placedOrder();
        send("staff@example.test", "STAFF", "/api/admin/orders/" + id + "/transitions",
            "{\"to\":\"AWAITING_PICKUP\"}").andExpect(status().isOk());

        mvc.perform(get("/api/admin/orders/" + id).with(user("admin@example.test").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.customerEmail").value(an))
            .andExpect(jsonPath("$.order.id").value(id))
            .andExpect(jsonPath("$.order.items[0].quantity").value(1))
            .andExpect(jsonPath("$.order.history[1].changedBy").value("staff@example.test"));
        mvc.perform(get("/api/orders/" + id).with(user(an).roles("CUSTOMER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.history[1].changedBy").doesNotExist());
    }

    @Test
    void ordersOfADeletedAccountStayVisible() throws Exception {
        long id = placedOrder();
        jdbc.update("update users set deleted_at = now(6) where email = ?", an);

        expectCount(1);
        mvc.perform(get("/api/admin/orders/" + id).with(user("staff@example.test").roles("STAFF")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.customerEmail").value(an));
    }

    @Test
    void onlyStaffAndAdminMayLook() throws Exception {
        long id = placedOrder();

        for (String url : List.of("/api/admin/orders", "/api/admin/orders/" + id)) {
            mvc.perform(get(url).with(user(an).roles("CUSTOMER"))).andExpect(status().isForbidden());
            mvc.perform(get(url)).andExpect(status().is4xxClientError());
        }
        mvc.perform(get("/api/admin/orders/" + Long.MAX_VALUE).with(user("staff@example.test").roles("STAFF")))
            .andExpect(status().isNotFound());
    }

    // ---------- ham tro giup ----------

    private ResultActions list(String... params) throws Exception {
        var request = get("/api/admin/orders").with(user("staff@example.test").roles("STAFF"));
        for (int i = 0; i < params.length; i += 2) {
            request = request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request);
    }

    /** So don cua An con lai sau khi loc. */
    private void expectCount(int count, String... params) throws Exception {
        List<String> all = new ArrayList<>(List.of("keyword", an));
        all.addAll(List.of(params));
        list(all.toArray(String[]::new)).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(count));
    }

    private String customer() {
        String unique = UUID.randomUUID().toString().replace("-", "");
        User newUser = new User();
        newUser.setEmail("adminlist-" + unique + "@example.test");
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
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions send(String email, String role, String url, String json) throws Exception {
        return mvc.perform(post(url).with(user(email).roles(role)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
