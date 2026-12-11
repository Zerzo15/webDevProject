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
import java.util.List;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.example.webApplication.Entity.Product;
import com.example.webApplication.Entity.ProductVariant;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Repository.ProductRepo;
import com.example.webApplication.Repository.ProductVariantRepo;
import com.example.webApplication.Repository.UserRepo;

/** Dat don chuyen khoan, xem QR, nhan vien xac nhan da nhan tien: tren MySQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "app.payment.bank.bin=970415",
    "app.payment.bank.account-no=1234567890",
    "app.payment.bank.account-name=TEST SHOP",
    "app.payment.bank.name=VietinBank",
    "app.payment.sepay.api-key=test-sepay-key"
})
class OrderBankTransferApiTest {

    private static final String STAFF = "staff@example.test";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepo userRepo;
    @Autowired private ProductRepo productRepo;
    @Autowired private ProductVariantRepo variantRepo;

    private final List<Long> userIds = new ArrayList<>();
    private Product product;
    private long variantId;
    private String customer;

    /** San pham 150.000d: mua 1 cai + ship 30.000d = 180.000d. */
    @BeforeEach
    void createData() throws Exception {
        String unique = UUID.randomUUID().toString().replace("-", "");
        User newUser = new User();
        newUser.setEmail("bank-" + unique + "@example.test");
        newUser.setPhone(unique.substring(0, 20));
        newUser.setPasswordHash("not-used-in-this-test");
        newUser.setEmailVerified(true);
        userIds.add(userRepo.save(newUser).getId());
        customer = newUser.getEmail();

        Product newProduct = new Product();
        newProduct.setName("Ao thun kiem thu chuyen khoan");
        newProduct.setSlug("bank-test-" + unique);
        newProduct.setBasePrice(new BigDecimal("150000"));
        product = productRepo.save(newProduct);
        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        variant.setSize("M");
        variant.setColor("Den");
        variant.setStockQuantity(5);
        variantId = variantRepo.save(variant).getId();

        mvc.perform(post("/api/cart/items").with(user(customer).roles("CUSTOMER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"variantId\":" + variantId + ",\"quantity\":1}")).andExpect(status().isOk());
    }

    @AfterEach
    void cleanUp() {
        userIds.forEach(id -> jdbc.update("delete from users where id = ?", id));
        jdbc.update("delete from product_variants where product_id = ?", product.getId());
        jdbc.update("delete from products where id = ?", product.getId());
    }

    private ResultActions webhook(String key, String json) throws Exception {
        var request = post("/api/payments/sepay-webhook").contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(key == null ? request : request.header("Authorization", "Apikey " + key));
    }

    private String transaction(long txId, String type, String amount, String content) {
        return "{\"id\":" + txId + ",\"accountNumber\":\"1234567890\",\"transferType\":\"" + type
            + "\",\"transferAmount\":" + amount + ",\"content\":\"" + content + "\",\"unknownField\":1}";
    }

    @Test
    void sepayWebhookMarksTheOrderPaidWhenTheMoneyArrives() throws Exception {
        long id = placeAndGetId("BANK_TRANSFER");

        webhook("test-sepay-key", transaction(9001, "in", "180000", "NGUYEN VAN A chuyen tien WELO" + id + " FT123"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.matched").value(true));

        mvc.perform(get("/api/orders/" + id + "/payment").with(user(customer).roles("CUSTOMER")))
            .andExpect(jsonPath("$.paymentStatus").value("PAID"));
        assertThat(jdbc.queryForObject("select paid_by from orders where id = ?", String.class, id))
            .isEqualTo("SePay #9001");

        // Gui lai cung thong bao: van 200, khong ghi de
        webhook("test-sepay-key", transaction(9002, "in", "180000", "WELO" + id))
            .andExpect(status().isOk()).andExpect(jsonPath("$.matched").value(false));
        assertThat(jdbc.queryForObject("select paid_by from orders where id = ?", String.class, id))
            .isEqualTo("SePay #9001");
    }

    @Test
    void sepayWebhookRejectsAWrongOrMissingKey() throws Exception {
        long id = placeAndGetId("BANK_TRANSFER");
        webhook("wrong-key", transaction(9003, "in", "180000", "WELO" + id)).andExpect(status().isUnauthorized());
        webhook(null, transaction(9003, "in", "180000", "WELO" + id)).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("select payment_status from orders where id = ?", String.class, id))
            .isEqualTo("UNPAID");
    }

    @Test
    void sepayWebhookIgnoresShortPaymentsOutgoingMoneyAndUnknownCodes() throws Exception {
        long id = placeAndGetId("BANK_TRANSFER");
        webhook("test-sepay-key", transaction(9004, "in", "179000", "WELO" + id)).andExpect(jsonPath("$.matched").value(false));
        webhook("test-sepay-key", transaction(9005, "out", "180000", "WELO" + id)).andExpect(jsonPath("$.matched").value(false));
        webhook("test-sepay-key", transaction(9006, "in", "180000", "khong co ma don")).andExpect(jsonPath("$.matched").value(false));
        webhook("test-sepay-key", transaction(9007, "in", "180000", "WELO999999999")).andExpect(jsonPath("$.matched").value(false));
        assertThat(jdbc.queryForObject("select payment_status from orders where id = ?", String.class, id))
            .isEqualTo("UNPAID");
    }

    @Test
    void bankTransferIsOfferedWhenConfigured() throws Exception {
        mvc.perform(get("/api/checkout/payment-methods").with(user(customer).roles("CUSTOMER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0]").value("COD"))
            .andExpect(jsonPath("$[1]").value("BANK_TRANSFER"));
    }

    @Test
    void bankTransferOrderStartsUnpaidAndShowsAQrForTheRightAmount() throws Exception {
        long id = place("BANK_TRANSFER")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.paymentMethod").value("BANK_TRANSFER"))
            .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
            .andReturn().getResponse().getContentAsString().transform(UnpaidIds::idOf);

        mvc.perform(get("/api/orders/" + id + "/payment").with(user(customer).roles("CUSTOMER")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(180000.0))
            .andExpect(jsonPath("$.transferContent").value("WELO" + id))
            .andExpect(jsonPath("$.accountNo").value("1234567890"))
            .andExpect(jsonPath("$.paymentStatus").value("UNPAID"))
            .andExpect(jsonPath("$.qrPayload").value(org.hamcrest.Matchers.containsString("5406180000")));
    }

    @Test
    void staffConfirmingPaymentMarksItPaidOnceAndTheCustomerSeesIt() throws Exception {
        long id = placeAndGetId("BANK_TRANSFER");

        confirm(id).andExpect(status().isOk())
            .andExpect(jsonPath("$.paymentStatus").value("PAID"))
            .andExpect(jsonPath("$.paidAt").exists());
        String paidBy = jdbc.queryForObject("select paid_by from orders where id = ?", String.class, id);
        assertThat(paidBy).isEqualTo(STAFF);

        // Goi lai khong ghi de nguoi xac nhan dau tien
        mvc.perform(post("/api/admin/orders/" + id + "/confirm-payment")
            .with(user("other-staff@example.test").roles("STAFF")).with(csrf())).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select paid_by from orders where id = ?", String.class, id))
            .isEqualTo(STAFF);

        mvc.perform(get("/api/orders/" + id).with(user(customer).roles("CUSTOMER")))
            .andExpect(jsonPath("$.paymentStatus").value("PAID"));
        mvc.perform(get("/api/orders/" + id + "/payment").with(user(customer).roles("CUSTOMER")))
            .andExpect(jsonPath("$.paymentStatus").value("PAID"));
    }

    @Test
    void codOrdersAreNotBankTransferOrders() throws Exception {
        long id = placeAndGetId(null);

        mvc.perform(get("/api/orders/" + id).with(user(customer).roles("CUSTOMER")))
            .andExpect(jsonPath("$.paymentMethod").value("COD"));
        mvc.perform(get("/api/orders/" + id + "/payment").with(user(customer).roles("CUSTOMER")))
            .andExpect(status().isBadRequest());
        confirm(id).andExpect(status().isBadRequest());
    }

    @Test
    void cancelledOrdersCannotBeConfirmedAsPaid() throws Exception {
        long id = placeAndGetId("BANK_TRANSFER");
        jdbc.update("update orders set status = 'CANCELLED' where id = ?", id);

        confirm(id).andExpect(status().isBadRequest());
    }

    @Test
    void customersCannotConfirmPaymentAndUnknownMethodsAreRejected() throws Exception {
        long id = placeAndGetId("BANK_TRANSFER");

        mvc.perform(post("/api/admin/orders/" + id + "/confirm-payment")
            .with(user(customer).roles("CUSTOMER")).with(csrf())).andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select payment_status from orders where id = ?", String.class, id))
            .isEqualTo("UNPAID");

        place("CRYPTO").andExpect(status().isBadRequest());
    }

    private long placeAndGetId(String method) throws Exception {
        return place(method).andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString().transform(UnpaidIds::idOf);
    }

    private ResultActions place(String method) throws Exception {
        String json = "{\"recipientName\":\"Nguyen Van An\",\"phone\":\"0901234567\","
            + "\"address\":\"12 Le Loi, Quan 1\",\"expectedTotal\":180000"
            + (method == null ? "" : ",\"paymentMethod\":\"" + method + "\"") + "}";
        return mvc.perform(post("/api/orders").with(user(customer).roles("CUSTOMER")).with(csrf())
            .header("Idempotency-Key", UUID.randomUUID().toString())
            .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions confirm(long id) throws Exception {
        return mvc.perform(post("/api/admin/orders/" + id + "/confirm-payment")
            .with(user(STAFF).roles("STAFF")).with(csrf()));
    }

    /** Lay id dau tien trong JSON tra ve. */
    private static final class UnpaidIds {
        static long idOf(String body) {
            return Long.parseLong(body.substring(body.indexOf(':') + 1, body.indexOf(',')));
        }
    }
}
