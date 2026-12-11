package com.example.webApplication.Controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;

/** GET /api/products/filter-options: cong khai, chi tinh san pham dang ban, size xep dung thu tu. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductFilterOptionsApiTest {

    private static final String HIDDEN_SIZE = "HIDDEN-SIZE";
    private static final String HIDDEN_COLOR = "Mau an kiem thu";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ProductRepo productRepo;
    @Autowired private ProductVariantRepo variantRepo;

    private Product active;
    private Product inactive;

    @BeforeEach
    void createData() {
        active = saveProduct("Ao dang ban", true, "99000");
        saveVariant(active, "XL", "Mau kiem thu A");
        saveVariant(active, "S", "Mau kiem thu A");
        saveVariant(active, "30", "Mau kiem thu B");
        saveVariant(active, "9", "Mau kiem thu B");

        inactive = saveProduct("Ao ngung ban", false, "9999999");
        saveVariant(inactive, HIDDEN_SIZE, HIDDEN_COLOR);
    }

    @AfterEach
    void cleanUp() {
        for (Product product : List.of(active, inactive)) {
            jdbc.update("delete from product_variants where product_id = ?", product.getId());
            jdbc.update("delete from products where id = ?", product.getId());
        }
    }

    @Test
    void isPublicAndListsSizesColorsAndPriceRange() throws Exception {
        mvc.perform(get("/api/products/filter-options"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sizes").isArray())
            .andExpect(jsonPath("$.colors").isArray())
            .andExpect(jsonPath("$.sizes", org.hamcrest.Matchers.hasItems("S", "XL", "9", "30")))
            .andExpect(jsonPath("$.colors", org.hamcrest.Matchers.hasItems("Mau kiem thu A", "Mau kiem thu B")))
            .andExpect(jsonPath("$.minPrice").isNumber())
            .andExpect(jsonPath("$.maxPrice").isNumber());
    }

    @Test
    void ignoresInactiveProductsAndOrdersLettersBeforeNumbers() throws Exception {
        String body = mvc.perform(get("/api/products/filter-options"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain(HIDDEN_SIZE).doesNotContain(HIDDEN_COLOR);
        // chu (S < XL) roi den so (9 < 30)
        assertThat(body.indexOf("\"S\"")).isLessThan(body.indexOf("\"XL\""));
        assertThat(body.indexOf("\"XL\"")).isLessThan(body.indexOf("\"9\""));
        assertThat(body.indexOf("\"9\"")).isLessThan(body.indexOf("\"30\""));
    }

    private Product saveProduct(String name, boolean isActive, String price) {
        Product product = new Product();
        product.setName(name);
        product.setSlug("filter-options-test-" + UUID.randomUUID().toString().replace("-", ""));
        product.setBasePrice(new BigDecimal(price));
        product.setActive(isActive);
        return productRepo.save(product);
    }

    private void saveVariant(Product product, String size, String color) {
        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        variant.setSize(size);
        variant.setColor(color);
        variant.setStockQuantity(3);
        variantRepo.save(variant);
    }
}
