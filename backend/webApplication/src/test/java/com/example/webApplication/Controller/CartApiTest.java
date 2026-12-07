package com.example.webApplication.Controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;
import com.example.webApplication.Repository.UserRepo;

/** Goi API that qua bo loc bao mat, tren MySQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CartApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private UserRepo userRepo;
    @Autowired private ProductRepo productRepo;
    @Autowired private ProductVariantRepo variantRepo;
    @Autowired private JdbcTemplate jdbc;

    private User owner;
    private User other;
    private Product product;
    private long variantId;

    @BeforeEach
    void createData() {
        owner = createUser();
        other = createUser();

        Product newProduct = new Product();
        newProduct.setName("Ao thun kiem thu gio hang");
        newProduct.setSlug("cart-test-" + UUID.randomUUID());
        newProduct.setBasePrice(new BigDecimal("150000"));
        product = productRepo.save(newProduct);

        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        variant.setSize("M");
        variant.setColor("Den");
        variant.setStockQuantity(3);
        variantId = variantRepo.save(variant).getId();
    }

    /** Xoa bang SQL de xoa duoc ca san pham da xoa mem. Gio hang bi xoa theo user. */
    @AfterEach
    void cleanUp() {
        jdbc.update("delete from users where id in (?, ?)", owner.getId(), other.getId());
        jdbc.update("delete from product_variants where id = ?", variantId);
        jdbc.update("delete from products where id = ?", product.getId());
    }

    @Test
    void emptyCartForNewCustomer() throws Exception {
        asOwner(get("/api/cart"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items").isEmpty())
            .andExpect(jsonPath("$.subtotal").value(0));
    }

    @Test
    void addingSameVariantTwiceAccumulatesAndDisablesPlusAtStockLimit() throws Exception {
        add(2).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].quantity").value(2))
            .andExpect(jsonPath("$.items[0].canIncrease").value(true));

        add(1).andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.items[0].quantity").value(3))
            .andExpect(jsonPath("$.items[0].maxQuantity").value(3))
            .andExpect(jsonPath("$.items[0].canIncrease").value(false))
            .andExpect(jsonPath("$.subtotal").value(450000.0));
    }

    @Test
    void goingOverStockIsRejectedAndCartIsUnchanged() throws Exception {
        add(2).andExpect(status().isOk());

        add(2).andExpect(status().isConflict());
        update(itemId(), 4).andExpect(status().isConflict());

        asOwner(get("/api/cart")).andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void quantityMustBePositive() throws Exception {
        add(0).andExpect(status().isBadRequest());
        add(-1).andExpect(status().isBadRequest());
    }

    @Test
    void whenStockDropsCustomerCanOnlyDecrease() throws Exception {
        add(3).andExpect(status().isOk());
        jdbc.update("update product_variants set stock_quantity = 1 where id = ?", variantId);

        asOwner(get("/api/cart"))
            .andExpect(jsonPath("$.items[0].status").value("INSUFFICIENT_STOCK"))
            .andExpect(jsonPath("$.items[0].canIncrease").value(false))
            .andExpect(jsonPath("$.subtotal").value(0));
        update(itemId(), 4).andExpect(status().isConflict());
        update(itemId(), 2).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void inactiveProductStaysInCartButCannotBeBought() throws Exception {
        add(1).andExpect(status().isOk());
        jdbc.update("update products set is_active = false where id = ?", product.getId());

        expectDiscontinued();
    }

    @Test
    void softDeletedProductStaysInCartButCannotBeBought() throws Exception {
        add(1).andExpect(status().isOk());
        jdbc.update("update products set deleted_at = now(6) where id = ?", product.getId());

        expectDiscontinued();
    }

    @Test
    void removedItemCanBeAddedAgain() throws Exception {
        add(1).andExpect(status().isOk());

        asOwner(delete("/api/cart/items/" + itemId()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items").isEmpty());
        add(1).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].quantity").value(1));
    }

    @Test
    void cannotTouchAnotherCustomersItem() throws Exception {
        add(1).andExpect(status().isOk());
        long itemId = itemId();

        mvc.perform(delete("/api/cart/items/" + itemId)
                .with(user(other.getEmail()).roles("CUSTOMER")).with(csrf()))
            .andExpect(status().isNotFound());
        mvc.perform(put("/api/cart/items/" + itemId)
                .with(user(other.getEmail()).roles("CUSTOMER")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":2}"))
            .andExpect(status().isNotFound());
    }

    @Test
    void onlyCustomersHaveACart() throws Exception {
        mvc.perform(get("/api/cart").with(user("admin@example.test").roles("ADMIN")))
            .andExpect(status().isForbidden());
    }

    @Test
    void changingCartRequiresCsrfToken() throws Exception {
        mvc.perform(post("/api/cart/items")
                .with(user(owner.getEmail()).roles("CUSTOMER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"variantId\":" + variantId + ",\"quantity\":1}"))
            .andExpect(status().isForbidden());
    }

    private void expectDiscontinued() throws Exception {
        asOwner(get("/api/cart"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].status").value("DISCONTINUED"))
            .andExpect(jsonPath("$.items[0].canIncrease").value(false))
            .andExpect(jsonPath("$.subtotal").value(0));
        add(1).andExpect(status().isConflict());
        update(itemId(), 2).andExpect(status().isConflict());
        asOwner(delete("/api/cart/items/" + itemId())).andExpect(status().isOk());
    }

    private ResultActions asOwner(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(owner.getEmail()).roles("CUSTOMER")).with(csrf()));
    }

    private ResultActions add(int quantity) throws Exception {
        return asOwner(post("/api/cart/items")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"variantId\":" + variantId + ",\"quantity\":" + quantity + "}"));
    }

    private ResultActions update(long itemId, int quantity) throws Exception {
        return asOwner(put("/api/cart/items/" + itemId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"quantity\":" + quantity + "}"));
    }

    private long itemId() {
        return jdbc.queryForObject(
            "select id from cart_items where product_variant_id = ?", Long.class, variantId);
    }

    private User createUser() {
        String unique = UUID.randomUUID().toString().replace("-", "");
        User newUser = new User();
        newUser.setEmail("cart-" + unique + "@example.test");
        newUser.setPhone(unique.substring(0, 20));
        newUser.setPasswordHash("not-used-in-this-test");
        newUser.setEmailVerified(true);
        return userRepo.save(newUser);
    }
}
