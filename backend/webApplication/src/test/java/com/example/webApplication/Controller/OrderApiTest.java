package com.example.webApplication.Controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.sql.Timestamp;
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

/** Dat, xem, huy don: goi that qua bo loc bao mat, tren MySQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderApiTest {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepo userRepo;
    @Autowired private ProductRepo productRepo;
    @Autowired private ProductVariantRepo variantRepo;

    private final List<Long> userIds = new ArrayList<>();
    private Product product;
    private long shirt;
    private long trousers;
    private String an;
    private String binh;
    private String code;
    /** Id cua voucher vua tao trong test nay; don hang chon voucher bang id. */
    private Long currentVoucherId;

    /** San pham 150.000d, hai bien the, moi bien the ton 5. */
    @BeforeEach
    void createData() {
        String unique = UUID.randomUUID().toString().replace("-", "");
        code = "O" + unique.substring(0, 7).toUpperCase();
        an = customer();
        binh = customer();

        Product newProduct = new Product();
        newProduct.setName("Ao thun kiem thu don hang");
        newProduct.setSlug("order-test-" + unique);
        newProduct.setBasePrice(new BigDecimal("150000"));
        product = productRepo.save(newProduct);
        shirt = variant("M");
        trousers = variant("L");
    }

    /** Xoa user truoc: gio, phieu, don va dong don xoa theo. */
    @AfterEach
    void cleanUp() {
        userIds.forEach(id -> jdbc.update("delete from users where id = ?", id));
        jdbc.update("delete from vouchers where code like ?", code + "%");
        jdbc.update("delete from product_variants where product_id = ?", product.getId());
        jdbc.update("delete from products where id = ?", product.getId());
    }

    // ---------- dat hang ----------

    @Test
    void orderingSavesOrderTakesStockUsesVoucherAndEmptiesCart() throws Exception {
        long voucherId = claimedVoucher(an);
        addToCart(an, shirt, 2);

        place(an, "k1", order(currentVoucherId, "300000"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING_CONFIRMATION"))
            .andExpect(jsonPath("$.recipientName").value("Nguyen Van An"))
            .andExpect(jsonPath("$.recipientPhone").value("0901234567"))
            .andExpect(jsonPath("$.note").value("Giao gio hanh chinh"))
            .andExpect(jsonPath("$.items[0].unitPrice").value(150000.0))
            .andExpect(jsonPath("$.subtotal").value(300000.0))
            .andExpect(jsonPath("$.discountAmount").value(30000.0))
            .andExpect(jsonPath("$.total").value(300000.0))
            .andExpect(jsonPath("$.voucherCode").value(code))
            .andExpect(jsonPath("$.history[0].to").value("PENDING_CONFIRMATION"));

        assertThat(stock(shirt)).isEqualTo(3);
        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isEqualTo(1);
        assertThat(number("select count(*) from voucher_usages where voucher_id = ?", voucherId)).isEqualTo(1);
        assertThat(number("select count(*) from user_vouchers where voucher_id = ? and used_at is not null",
            voucherId)).isEqualTo(1);
        assertThat(number("select count(*) from cart_items where product_variant_id = ?", shirt)).isZero();
    }

    @Test
    void sendingTheSameKeyAgainReturnsTheSameOrder() throws Exception {
        addToCart(an, shirt, 2);
        long first = idOf(place(an, "k1", order(null, "330000")).andExpect(status().isCreated()));

        long second = idOf(place(an, "k1", order(null, "330000")).andExpect(status().isOk()));

        assertThat(second).isEqualTo(first);
        assertThat(stock(shirt)).isEqualTo(3);
    }

    @Test
    void twoCustomersMayUseTheSameKey() throws Exception {
        addToCart(an, shirt, 1);
        addToCart(binh, shirt, 1);

        long first = idOf(place(an, "same", order(null, "180000")).andExpect(status().isCreated()));
        long second = idOf(place(binh, "same", order(null, "180000")).andExpect(status().isCreated()));

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void doubleClickCreatesOneOrder() throws Exception {
        addToCart(an, shirt, 2);

        assertThat(atTheSameTime(
            () -> statusOf(place(an, "k1", order(null, "330000"))),
            () -> statusOf(place(an, "k1", order(null, "330000"))))).containsExactly(200, 201);

        assertThat(orderCount()).isEqualTo(1);
        assertThat(stock(shirt)).isEqualTo(3);
    }

    @Test
    void lastItemGoesToExactlyOneCustomerAndTheOtherKeepsEverything() throws Exception {
        long voucherId = claimedVoucher(binh);
        claim(an, voucherId);
        setStock(shirt, 1);
        addToCart(an, shirt, 1);
        addToCart(binh, shirt, 1);

        assertThat(atTheSameTime(
            () -> statusOf(place(an, "a", order(currentVoucherId, "165000"))),
            () -> statusOf(place(binh, "b", order(currentVoucherId, "165000"))))).containsExactly(201, 409);

        assertThat(stock(shirt)).isZero();
        assertThat(orderCount()).isEqualTo(1);
        // Nguoi thua khong mat gi: phieu va gio con nguyen
        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isEqualTo(1);
        assertThat(number("select count(*) from user_vouchers where voucher_id = ? and used_at is null",
            voucherId)).isEqualTo(1);
        assertThat(number("select count(*) from cart_items where product_variant_id = ?", shirt)).isEqualTo(1);
    }

    /** Cung voucher va cung hai bien the, them theo thu tu nguoc nhau: khong duoc deadlock. */
    @RepeatedTest(5)
    void simultaneousOrdersSharingVoucherAndProductsBothSucceed() throws Exception {
        long voucherId = claimedVoucher(an);
        claim(binh, voucherId);
        addToCart(an, shirt, 1);
        addToCart(an, trousers, 1);
        addToCart(binh, trousers, 1);
        addToCart(binh, shirt, 1);

        assertThat(atTheSameTime(
            () -> statusOf(place(an, "a", order(currentVoucherId, "300000"))),
            () -> statusOf(place(binh, "b", order(currentVoucherId, "300000"))))).containsExactly(201, 201);

        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isEqualTo(2);
        assertThat(stock(shirt)).isEqualTo(3);
        assertThat(stock(trousers)).isEqualTo(3);
    }

    @Test
    void changedPriceCreatesNoOrder() throws Exception {
        addToCart(an, shirt, 2);
        jdbc.update("update products set base_price = 180000 where id = ?", product.getId());

        place(an, "k1", order(null, "330000"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("PRICE_CHANGED"));
        assertThat(orderCount()).isZero();
        assertThat(stock(shirt)).isEqualTo(5);

        // Bam lai voi tong moi thi duoc
        place(an, "k1", order(null, "390000")).andExpect(status().isCreated());
    }

    @Test
    void swappedCartItemsWithSameTotalAreRejectedByFingerprint() throws Exception {
        addToCart(an, shirt, 1);
        String previewJson = mvc.perform(post("/api/checkout/preview")
                .with(user(an).roles("CUSTOMER")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        String staleFingerprint = previewJson.replaceAll(".*\"cartFingerprint\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        // Doi sang bien the khac co cung gia 150.000d -> tong van la 180.000d nhung gio da khac
        jdbc.update("delete from cart_items where product_variant_id = ?", shirt);
        addToCart(an, trousers, 1);

        String bodyWithStaleFingerprint = order(null, "180000")
            .replace("}", ",\"cartFingerprint\":\"" + staleFingerprint + "\"}");
        place(an, "k-swap", bodyWithStaleFingerprint)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("CART_CHANGED"));
        assertThat(orderCount()).isZero();
        assertThat(stock(trousers)).isEqualTo(5);

        // Xem lai preview moi va dat voi fingerprint moi thi thanh cong
        String freshPreview = mvc.perform(post("/api/checkout/preview")
                .with(user(an).roles("CUSTOMER")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        String freshFingerprint = freshPreview.replaceAll(".*\"cartFingerprint\"\\s*:\\s*\"([^\"]+)\".*", "$1");
        String bodyWithFreshFingerprint = order(null, "180000")
            .replace("}", ",\"cartFingerprint\":\"" + freshFingerprint + "\"}");
        place(an, "k-swap", bodyWithFreshFingerprint).andExpect(status().isCreated());
        assertThat(stock(trousers)).isEqualTo(4);
    }

    @Test
    void orderKeepsItsPriceWhenTheProductPriceChangesLater() throws Exception {
        addToCart(an, shirt, 1);
        long id = idOf(place(an, "k1", order(null, "180000")));

        jdbc.update("update products set base_price = 999000 where id = ?", product.getId());

        asCustomer(an, "/api/orders/" + id).andExpect(jsonPath("$.items[0].unitPrice").value(150000.0));
    }

    @Test
    void outOfStockOrUnclaimedVoucherOrEmptyCartIsRejected() throws Exception {
        place(an, "k0", order(null, "0")).andExpect(status().isBadRequest());

        voucher();
        addToCart(an, shirt, 2);
        place(an, "k1", order(currentVoucherId, "300000"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("VOUCHER_NOT_CLAIMED"));

        setStock(shirt, 1);
        place(an, "k2", order(null, "330000")).andExpect(status().isConflict());

        assertThat(orderCount()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"NO_KEY", "LONG_KEY", "NO_NAME", "BAD_PHONE", "NO_ADDRESS", "LONG_NOTE", "NO_TOTAL"})
    void invalidOrderIsBadRequest(String scenario) throws Exception {
        addToCart(an, shirt, 1);
        String key = "k1";
        String json = order(null, "180000");
        switch (scenario) {
            case "NO_KEY" -> key = null;
            case "LONG_KEY" -> key = "x".repeat(65);
            case "NO_NAME" -> json = json.replace("Nguyen Van An", " ");
            case "BAD_PHONE" -> json = json.replace("0901234567", "12345");
            case "NO_ADDRESS" -> json = json.replace("12 Le Loi, Quan 1", "");
            case "LONG_NOTE" -> json = json.replace("Giao gio hanh chinh", "x".repeat(501));
            case "NO_TOTAL" -> json = json.replace(",\"expectedTotal\":180000", "");
            default -> throw new IllegalArgumentException(scenario);
        }

        place(an, key, json).andExpect(status().isBadRequest());
        assertThat(orderCount()).isZero();
    }

    @Test
    void onlyCustomersWithCsrfTokenCanOrder() throws Exception {
        mvc.perform(post("/api/orders").with(user("admin@example.test").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(order(null, "0")))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/orders").with(user(an).roles("CUSTOMER"))
                .contentType(MediaType.APPLICATION_JSON).content(order(null, "0")))
            .andExpect(status().isForbidden());
    }

    // ---------- xem ----------

    @Test
    void listShowsOnlyOwnOrdersAndFiltersByStatus() throws Exception {
        long id = placedOrder(an, 2);
        placedOrder(binh, 1);

        asCustomer(an, "/api/orders")
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].id").value(id))
            .andExpect(jsonPath("$.content[0].itemCount").value(2));
        asCustomer(an, "/api/orders?status=CANCELLED").andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/orders?sort=idempotencyKey,asc").with(user(an).roles("CUSTOMER")))
            .andExpect(status().isBadRequest());
    }

    @Test
    void anotherCustomersOrderIsNotFound() throws Exception {
        long id = placedOrder(an, 1);

        mvc.perform(get("/api/orders/" + id).with(user(binh).roles("CUSTOMER"))).andExpect(status().isNotFound());
        cancel(binh, id).andExpect(status().isNotFound());

        assertThat(statusInDatabase(id)).isEqualTo("PENDING_CONFIRMATION");
    }

    @Test
    void oldOrderStillOpensAndRestocksAfterProductAndVoucherAreDeleted() throws Exception {
        long voucherId = claimedVoucher(an);
        addToCart(an, shirt, 2);
        long id = idOf(place(an, "k1", order(currentVoucherId, "300000")));
        jdbc.update("update products set deleted_at = now(6) where id = ?", product.getId());
        jdbc.update("update vouchers set deleted_at = now(6) where id = ?", voucherId);

        asCustomer(an, "/api/orders/" + id)
            .andExpect(jsonPath("$.items[0].productName").value("Ao thun kiem thu don hang"))
            .andExpect(jsonPath("$.voucherCode").value(code));
        cancel(an, id).andExpect(status().isOk());
        assertThat(stock(shirt)).isEqualTo(5);
    }

    // ---------- huy ----------

    @ParameterizedTest
    @ValueSource(strings = {"PENDING_CONFIRMATION", "AWAITING_PICKUP"})
    void cancellingBeforeShippingRestocksButTheVoucherIsLost(String current) throws Exception {
        long voucherId = claimedVoucher(an);
        addToCart(an, shirt, 2);
        long id = idOf(place(an, "k1", order(currentVoucherId, "300000")));
        setStatus(id, current);

        cancel(an, id)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(stock(shirt)).isEqualTo(5);
        asCustomer(an, "/api/vouchers/mine").andExpect(jsonPath("$.length()").value(0));
        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isEqualTo(1);

        // Huy lan hai khong cong kho lan nua
        cancel(an, id).andExpect(status().isConflict());
        assertThat(stock(shirt)).isEqualTo(5);
    }

    @Test
    void cancellingWhileShippingWaitsForTheGoodsToComeBack() throws Exception {
        long id = placedOrder(an, 2);
        setStatus(id, "SHIPPING");

        cancel(an, id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RETURNING"));
        assertThat(stock(shirt)).isEqualTo(3);
        cancel(an, id).andExpect(status().isConflict());
        receive(an, "CUSTOMER", id).andExpect(status().isForbidden());

        receive("staff@example.test", "STAFF", id)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stock(shirt)).isEqualTo(5);

        receive("staff@example.test", "STAFF", id).andExpect(status().isConflict());
        assertThat(stock(shirt)).isEqualTo(5);
    }

    @ParameterizedTest
    @ValueSource(strings = {"DELIVERED", "COMPLETED"})
    void deliveredOrderCannotBeCancelled(String current) throws Exception {
        long id = placedOrder(an, 1);
        setStatus(id, current);

        cancel(an, id).andExpect(status().isConflict());

        assertThat(statusInDatabase(id)).isEqualTo(current);
        assertThat(stock(shirt)).isEqualTo(4);
    }

    @Test
    void receivingAReturnNeedsAReturningOrder() throws Exception {
        long id = placedOrder(an, 1);

        receive("admin@example.test", "ADMIN", id).andExpect(status().isConflict());

        assertThat(statusInDatabase(id)).isEqualTo("PENDING_CONFIRMATION");
    }

    // ---------- shop huy va giao that bai ----------

    @ParameterizedTest
    @ValueSource(strings = {"PENDING_CONFIRMATION", "AWAITING_PICKUP"})
    void shopCancellingReturnsStockAndVoucher(String current) throws Exception {
        long voucherId = claimedVoucher(an);
        long id = orderWithVoucher();
        setStatus(id, current);

        shopMove(id, "CANCELLED", "OUT_OF_STOCK", null)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"))
            .andExpect(jsonPath("$.history[1].reason").value("OUT_OF_STOCK"));

        assertThat(stock(shirt)).isEqualTo(5);
        assertVoucherReturned(voucherId);

        // Huy lan hai khong cong them lan nao
        shopMove(id, "CANCELLED", "OUT_OF_STOCK", null).andExpect(status().isConflict());
        assertThat(stock(shirt)).isEqualTo(5);
        assertVoucherReturned(voucherId);

        // Phieu tra ve dung lai duoc
        orderWithVoucher();
    }

    @Test
    void shopCancellingWorksWhenTheVoucherWasDeleted() throws Exception {
        long voucherId = claimedVoucher(an);
        long id = orderWithVoucher();
        jdbc.update("update vouchers set deleted_at = now(6) where id = ?", voucherId);

        shopMove(id, "CANCELLED", "SHOP_OTHER", "Ao bi loi").andExpect(status().isOk())
            .andExpect(jsonPath("$.history[1].reason").value("SHOP_OTHER: Ao bi loi"));

        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isZero();
    }

    @Test
    void failedDeliveryReturnsVoucherOnlyWhenGoodsArrive() throws Exception {
        long voucherId = claimedVoucher(an);
        long id = orderWithVoucher();
        setStatus(id, "SHIPPING");

        shopMove(id, "RETURNING", "UNREACHABLE", null).andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RETURNING"));
        assertThat(stock(shirt)).isEqualTo(3);
        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isEqualTo(1);
        shopMove(id, "CANCELLED", "UNREACHABLE", null).andExpect(status().isConflict());

        receive("staff@example.test", "STAFF", id).andExpect(status().isOk());
        assertThat(stock(shirt)).isEqualTo(5);
        assertVoucherReturned(voucherId);
    }

    @Test
    void returnStartedByTheCustomerKeepsTheVoucherUsed() throws Exception {
        long voucherId = claimedVoucher(an);
        long id = orderWithVoucher();
        setStatus(id, "SHIPPING");
        cancel(an, id).andExpect(status().isOk());

        receive("staff@example.test", "STAFF", id).andExpect(status().isOk());

        assertThat(stock(shirt)).isEqualTo(5);
        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isEqualTo(1);
        asCustomer(an, "/api/vouchers/mine").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void shopCannotCancelOrReturnFromTheWrongStep() throws Exception {
        long id = placedOrder(an, 1);

        shopMove(id, "RETURNING", "UNREACHABLE", null).andExpect(status().isConflict());
        setStatus(id, "SHIPPING");
        shopMove(id, "CANCELLED", "OUT_OF_STOCK", null).andExpect(status().isConflict());

        assertThat(statusInDatabase(id)).isEqualTo("SHIPPING");
        assertThat(stock(shirt)).isEqualTo(4);
    }

    @Test
    void reasonMustComeFromTheListOfTheRole() throws Exception {
        long id = placedOrder(an, 1);

        shopMove(id, "CANCELLED", null, null).andExpect(status().isBadRequest());
        shopMove(id, "CANCELLED", "CHANGED_MIND", null).andExpect(status().isBadRequest());
        shopMove(id, "CANCELLED", "SHOP_OTHER", "  ").andExpect(status().isBadRequest());
        shopMove(id, "CANCELLED", "OUT_OF_STOCK", "x".repeat(201)).andExpect(status().isBadRequest());
        String url = "/api/orders/" + id + "/cancel";
        send(an, url, "").andExpect(status().isBadRequest());
        send(an, url, "{\"reasonCode\":\"OUT_OF_STOCK\"}").andExpect(status().isBadRequest());
        send(an, url, "{\"reasonCode\":\"OTHER\"}").andExpect(status().isBadRequest());
        assertThat(statusInDatabase(id)).isEqualTo("PENDING_CONFIRMATION");

        send(an, url, "{\"reasonCode\":\"OTHER\",\"note\":\"Doi y\"}").andExpect(status().isOk())
            .andExpect(jsonPath("$.history[1].reason").value("OTHER: Doi y"));
    }

    @Test
    void cancelReasonsDependOnTheRole() throws Exception {
        asCustomer(an, "/api/orders/cancel-reasons")
            .andExpect(jsonPath("$[0]").value("CHANGE_ADDRESS_OR_PHONE"))
            .andExpect(jsonPath("$.length()").value(6));
        mvc.perform(get("/api/orders/cancel-reasons").with(user("staff@example.test").roles("STAFF")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0]").value("OUT_OF_STOCK"));
        mvc.perform(get("/api/orders/cancel-reasons")).andExpect(status().is4xxClientError());
    }

    @RepeatedTest(5)
    void shopAndCustomerCancellingTogetherOnlyOneWins() throws Exception {
        long voucherId = claimedVoucher(an);
        long id = orderWithVoucher();

        assertThat(atTheSameTime(
            () -> statusOf(cancel(an, id)),
            () -> statusOf(shopMove(id, "CANCELLED", "OUT_OF_STOCK", null)))).containsExactly(200, 409);

        assertThat(stock(shirt)).isEqualTo(5);
        // Ben thang quyet dinh so phan voucher
        boolean shopWon = jdbc.queryForObject(
            "select count(*) from order_status_history where order_id = ? and reason = 'OUT_OF_STOCK'",
            Integer.class, id) == 1;
        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isEqualTo(shopWon ? 0 : 1);
    }

    /** Hai nhan vien cung bam huy mot don: kho va voucher chi duoc tra mot lan. */
    @RepeatedTest(5)
    void twoShopCancellationsTogetherReturnStockAndVoucherOnce() throws Exception {
        long voucherId = claimedVoucher(an);
        long id = orderWithVoucher();

        assertThat(atTheSameTime(
            () -> statusOf(shopMove(id, "CANCELLED", "OUT_OF_STOCK", null)),
            () -> statusOf(shopMove(id, "CANCELLED", "UNREACHABLE", null)))).containsExactly(200, 409);

        assertThat(stock(shirt)).isEqualTo(5);
        assertVoucherReturned(voucherId);
    }

    // ---------- ham tro giup ----------

    /** An dat 2 ao bang voucher da nhan. */
    private long orderWithVoucher() throws Exception {
        addToCart(an, shirt, 2);
        return idOf(place(an, UUID.randomUUID().toString(), order(currentVoucherId, "300000")).andExpect(status().isCreated()));
    }

    private ResultActions shopMove(long id, String to, String reasonCode, String note) throws Exception {
        String json = "{\"to\":\"" + to + "\""
            + (reasonCode == null ? "" : ",\"reasonCode\":\"" + reasonCode + "\"")
            + (note == null ? "" : ",\"note\":\"" + note + "\"") + "}";
        return mvc.perform(post("/api/admin/orders/" + id + "/transitions")
            .with(user("staff@example.test").roles("STAFF")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void assertVoucherReturned(long voucherId) throws Exception {
        assertThat(number("select used_count from vouchers where id = ?", voucherId)).isZero();
        assertThat(number("select count(*) from voucher_usages where voucher_id = ?", voucherId)).isZero();
        asCustomer(an, "/api/vouchers/mine").andExpect(jsonPath("$.length()").value(1));
    }

    private String customer() {
        String unique = UUID.randomUUID().toString().replace("-", "");
        User newUser = new User();
        newUser.setEmail("order-" + unique + "@example.test");
        newUser.setPhone(unique.substring(0, 20));
        newUser.setPasswordHash("not-used-in-this-test");
        newUser.setEmailVerified(true);
        userIds.add(userRepo.save(newUser).getId());
        return newUser.getEmail();
    }

    private long variant(String size) {
        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        variant.setSize(size);
        variant.setColor("Den");
        variant.setStockQuantity(5);
        return variantRepo.save(variant).getId();
    }

    /** Voucher giam 10%. */
    private long voucher() {
        jdbc.update("""
            insert into vouchers (created_at, code, type, discount_value, min_order_amount,
                                  start_date, end_date, usage_limit, used_count, is_active)
            values (now(6), ?, 'PERCENT', 10, 0, ?, ?, 10, 0, true)
            """, code, Timestamp.from(Instant.now().minus(Duration.ofDays(1))),
            Timestamp.from(Instant.now().plus(Duration.ofDays(30))));
        currentVoucherId = jdbc.queryForObject("select id from vouchers where code = ?", Long.class, code);
        return currentVoucherId;
    }

    private long claimedVoucher(String email) throws Exception {
        long id = voucher();
        claim(email, id);
        return id;
    }

    private void claim(String email, long voucherId) throws Exception {
        send(email, "/api/vouchers/" + voucherId + "/claim", "").andExpect(status().isCreated());
    }

    private void addToCart(String email, long variantId, int quantity) throws Exception {
        send(email, "/api/cart/items", "{\"variantId\":" + variantId + ",\"quantity\":" + quantity + "}")
            .andExpect(status().isOk());
    }

    private ResultActions send(String email, String url, String json) throws Exception {
        return mvc.perform(post(url).with(user(email).roles("CUSTOMER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions asCustomer(String email, String url) throws Exception {
        return mvc.perform(get(url).with(user(email).roles("CUSTOMER"))).andExpect(status().isOk());
    }

    private static String order(Long voucherId, String expectedTotal) {
        return "{\"recipientName\":\"Nguyen Van An\",\"phone\":\"0901234567\","
            + "\"address\":\"12 Le Loi, Quan 1\",\"note\":\"Giao gio hanh chinh\","
            + (voucherId == null ? "" : "\"voucherId\":" + voucherId + ",")
            + "\"x\":0,\"expectedTotal\":" + expectedTotal + "}";
    }

    private ResultActions place(String email, String key, String json) throws Exception {
        var request = post("/api/orders").with(user(email).roles("CUSTOMER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(json);
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return mvc.perform(request);
    }

    private long placedOrder(String email, int quantity) throws Exception {
        addToCart(email, shirt, quantity);
        String total = String.valueOf(150000 * quantity + 30000);
        return idOf(place(email, UUID.randomUUID().toString(), order(null, total)).andExpect(status().isCreated()));
    }

    private ResultActions cancel(String email, long orderId) throws Exception {
        return send(email, "/api/orders/" + orderId + "/cancel", "{\"reasonCode\":\"CHANGED_MIND\"}");
    }

    private ResultActions receive(String email, String role, long orderId) throws Exception {
        return mvc.perform(post("/api/admin/orders/" + orderId + "/receive-return")
            .with(user(email).roles(role)).with(csrf()));
    }

    private long idOf(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.substring(body.indexOf(':') + 1, body.indexOf(',')));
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

    private int stock(long variantId) {
        return number("select stock_quantity from product_variants where id = ?", variantId);
    }

    private void setStock(long variantId, int quantity) {
        jdbc.update("update product_variants set stock_quantity = ? where id = ?", quantity, variantId);
    }

    private void setStatus(long orderId, String status) {
        jdbc.update("update orders set status = ? where id = ?", status, orderId);
    }

    private String statusInDatabase(long orderId) {
        return jdbc.queryForObject("select status from orders where id = ?", String.class, orderId);
    }

    private int orderCount() {
        return userIds.stream().mapToInt(id -> number("select count(*) from orders where user_id = ?", id)).sum();
    }

    private int number(String sql, long id) {
        return jdbc.queryForObject(sql, Integer.class, id);
    }
}
