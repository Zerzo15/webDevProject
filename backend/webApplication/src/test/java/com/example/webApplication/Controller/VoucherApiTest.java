package com.example.webApplication.Controller;

import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.example.webApplication.Entity.User;
import com.example.webApplication.Repository.UserRepo;

/**
 * API admin voucher, goi that qua bo loc bao mat, tren MySQL that.
 *
 * Test viet truoc khi co code: chi dung JSON, JdbcTemplate va UserRepo nen bien dich duoc
 * khi chua co VoucherService/Controller. Moi test dung ma tien to ngau nhien (prefix) de
 * khong dung vao du lieu khac, va don dep theo prefix.
 *
 * Quy uoc bo loc "hieu luc": validFrom giu voucher co endDate >= validFrom,
 * validTo giu voucher co startDate <= validTo (khoang hieu luc giao nhau).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VoucherApiTest {

    private static final String BASE = "/api/admin/vouchers";
    // Voucher chi co hieu luc toi da 2 thang ke tu luc tao, nen ngay phai tinh tu bay gio
    private static final String START = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString();
    private static final String END = Instant.now().plus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepo userRepo;

    /** 8 ky tu chu hoa/so, dung lam tien to ma voucher cua rieng moi test. */
    private String prefix;
    private Long userId;

    @BeforeEach
    void setUp() {
        prefix = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 7).toUpperCase();
    }

    /** Xoa user truoc (don hang xoa theo, usages xoa theo), roi xoa voucher ca ban da xoa mem. */
    @AfterEach
    void cleanUp() {
        if (userId != null) {
            jdbc.update("delete from users where id = ?", userId);
        }
        jdbc.update("delete from vouchers where code like ?", "%" + prefix + "%");
    }

    // ---------- tao ----------

    @Test
    void createPercentVoucher() throws Exception {
        admin(post(BASE).contentType(MediaType.APPLICATION_JSON)
                .content(body(prefix + "A", "PERCENT", "10", "50000", "100000", START, END, 100)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.code").value(prefix + "A"))
            .andExpect(jsonPath("$.type").value("PERCENT"))
            .andExpect(jsonPath("$.discountValue").value(10.0))
            .andExpect(jsonPath("$.maxDiscountAmount").value(50000.0))
            .andExpect(jsonPath("$.minOrderAmount").value(100000.0))
            .andExpect(jsonPath("$.usageLimit").value(100))
            .andExpect(jsonPath("$.usedCount").value(0))
            .andExpect(jsonPath("$.used").value(false))
            .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void createFixedAmountAndFreeShipVouchers() throws Exception {
        admin(post(BASE).contentType(MediaType.APPLICATION_JSON)
                .content(body(prefix + "B", "FIXED_AMOUNT", "30000", null, "0", START, END, 10)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.type").value("FIXED_AMOUNT"))
            .andExpect(jsonPath("$.maxDiscountAmount").doesNotExist());

        admin(post(BASE).contentType(MediaType.APPLICATION_JSON)
                .content(body(prefix + "C", "FREESHIP", "20000", null, "0", START, END, 10)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.type").value("FREESHIP"))
            .andExpect(jsonPath("$.discountValue").value(0));
    }

    @Test
    void freeShipNeedsNoDiscountValue() throws Exception {
        String json = body(prefix + "A", "FREESHIP", "0", null, "0", START, END, 10)
            .replace("\"discountValue\":0,", "");

        admin(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.discountValue").value(0));
    }

    @Test
    void createIgnoresUsedCountSentByClient() throws Exception {
        String json = body(prefix + "A", "PERCENT", "10", null, "0", START, END, 100)
            .replace("{", "{\"usedCount\":99,");

        admin(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.usedCount").value(0))
            .andExpect(jsonPath("$.used").value(false));
    }

    @Test
    void duplicateCodeIsAllowedAndEachVoucherHasItsOwnId() throws Exception {
        create(prefix + "A", "PERCENT", "10").andExpect(status().isCreated());

        create(prefix + "A", "FIXED_AMOUNT", "5000").andExpect(status().isCreated());

        assertEquals(2, jdbc.queryForObject(
            "select count(distinct id) from vouchers where code = ?", Integer.class, prefix + "A"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "PERCENT_OVER_100", "PERCENT_ZERO", "PERCENT_MAX_NOT_POSITIVE",
        "FIXED_WITH_MAX_DISCOUNT", "FIXED_ZERO", "FREESHIP_NEGATIVE",
        "END_BEFORE_START", "END_EQUALS_START", "NEGATIVE_MIN_ORDER", "USAGE_LIMIT_ZERO",
        "LOWERCASE_CODE", "CODE_WITH_SPACE", "CODE_TOO_LONG", "BLANK_CODE", "MISSING_TYPE",
        "VALUE_TOO_LARGE", "MAX_DISCOUNT_TOO_LARGE", "MIN_ORDER_TOO_LARGE",
        "END_DATE_TOO_FAR", "START_DATE_TOO_OLD"
    })
    void invalidVoucherIsBadRequest(String scenario) throws Exception {
        String code = prefix + "A";
        String json = switch (scenario) {
            case "PERCENT_OVER_100" -> body(code, "PERCENT", "101", null, "0", START, END, 10);
            case "PERCENT_ZERO" -> body(code, "PERCENT", "0", null, "0", START, END, 10);
            case "PERCENT_MAX_NOT_POSITIVE" -> body(code, "PERCENT", "10", "0", "0", START, END, 10);
            case "FIXED_WITH_MAX_DISCOUNT" -> body(code, "FIXED_AMOUNT", "5000", "1000", "0", START, END, 10);
            case "FIXED_ZERO" -> body(code, "FIXED_AMOUNT", "0", null, "0", START, END, 10);
            case "FREESHIP_NEGATIVE" -> body(code, "FREESHIP", "-1", null, "0", START, END, 10);
            case "END_BEFORE_START" -> body(code, "PERCENT", "10", null, "0", END, START, 10);
            case "END_EQUALS_START" -> body(code, "PERCENT", "10", null, "0", START, START, 10);
            case "NEGATIVE_MIN_ORDER" -> body(code, "PERCENT", "10", null, "-1", START, END, 10);
            case "USAGE_LIMIT_ZERO" -> body(code, "PERCENT", "10", null, "0", START, END, 0);
            case "LOWERCASE_CODE" -> body(code.toLowerCase(), "PERCENT", "10", null, "0", START, END, 10);
            case "CODE_WITH_SPACE" -> body(prefix + " A", "PERCENT", "10", null, "0", START, END, 10);
            case "CODE_TOO_LONG" -> body(prefix + "X".repeat(30), "PERCENT", "10", null, "0", START, END, 10);
            case "BLANK_CODE" -> body("", "PERCENT", "10", null, "0", START, END, 10);
            case "MISSING_TYPE" -> body(code, null, "10", null, "0", START, END, 10);
            case "VALUE_TOO_LARGE" -> body(code, "FIXED_AMOUNT", "10000000000", null, "0", START, END, 10);
            case "MAX_DISCOUNT_TOO_LARGE" -> body(code, "PERCENT", "10", "10000000000", "0", START, END, 10);
            case "MIN_ORDER_TOO_LARGE" -> body(code, "PERCENT", "10", null, "10000000000", START, END, 10);
            case "END_DATE_TOO_FAR" -> body(code, "PERCENT", "10", null, "0", START, Instant.now().plus(70, ChronoUnit.DAYS).toString(), 10);
            case "START_DATE_TOO_OLD" -> body(code, "PERCENT", "10", null, "0", Instant.now().minus(1, ChronoUnit.DAYS).toString(), END, 10);
            default -> throw new IllegalArgumentException(scenario);
        };

        admin(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isBadRequest());
    }

    // ---------- doc ----------

    @Test
    void getVoucherById() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        admin(get(BASE + "/" + id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.code").value(prefix + "A"));
    }

    @Test
    void unknownVoucherIsNotFound() throws Exception {
        admin(get(BASE + "/999999999")).andExpect(status().isNotFound());
    }

    // ---------- danh sach, 5 bo loc, sap xep, phan trang ----------

    @Test
    void listFiltersByCodeKeyword() throws Exception {
        insert(prefix + "SUMMER", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        insert(prefix + "WINTER", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        list("code=" + prefix + "sum")
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].code").value(prefix + "SUMMER"));
    }

    @Test
    void listFiltersByType() throws Exception {
        insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        insert(prefix + "B", "FIXED_AMOUNT", "5000", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        insert(prefix + "C", "FREESHIP", "20000", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        list("code=" + prefix + "&type=FIXED_AMOUNT")
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].code").value(prefix + "B"));
    }

    @Test
    void listFiltersByActiveFlag() throws Exception {
        insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        insert(prefix + "B", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, false);

        list("code=" + prefix + "&active=false")
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].code").value(prefix + "B"));
        list("code=" + prefix + "&active=true")
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].code").value(prefix + "A"));
    }

    @Test
    void listFiltersByValidityRange() throws Exception {
        insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-06-30", 10, 0, true);
        insert(prefix + "B", "PERCENT", "10", null, "0", "2031-01-01", "2031-06-30", 10, 0, true);
        insert(prefix + "C", "PERCENT", "10", null, "0", "2032-01-01", "2032-06-30", 10, 0, true);

        list("code=" + prefix + "&validFrom=2030-12-01T00:00:00Z&validTo=2031-12-31T00:00:00Z")
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].code").value(prefix + "B"));
    }

    @Test
    void listFiltersByMinOrderRange() throws Exception {
        insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        insert(prefix + "B", "PERCENT", "10", null, "200000", "2030-01-01", "2030-12-31", 10, 0, true);
        insert(prefix + "C", "PERCENT", "10", null, "500000", "2030-01-01", "2030-12-31", 10, 0, true);

        list("code=" + prefix + "&minOrderFrom=100000&minOrderTo=300000")
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].code").value(prefix + "B"));
    }

    @Test
    void listSortsByMultipleColumnsAndReportsPageRange() throws Exception {
        insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        insert(prefix + "B", "PERCENT", "30", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        insert(prefix + "C", "FIXED_AMOUNT", "5000", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        // type tang dan (FIXED_AMOUNT truoc PERCENT), cung loai thi giam gia giam dan
        list("code=" + prefix + "&sort=type,asc&sort=discountValue,desc&page=0&size=10")
            .andExpect(jsonPath("$.content[0].code").value(prefix + "C"))
            .andExpect(jsonPath("$.content[1].code").value(prefix + "B"))
            .andExpect(jsonPath("$.content[2].code").value(prefix + "A"))
            .andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.from").value(1))
            .andExpect(jsonPath("$.to").value(3));
    }

    @Test
    void listIsPaged() throws Exception {
        for (int i = 0; i < 12; i++) {
            insert(prefix + String.format("%02d", i), "PERCENT", "10", null, "0",
                "2030-01-01", "2030-12-31", 10, 0, true);
        }

        list("code=" + prefix + "&sort=code,asc&page=1&size=10")
            .andExpect(jsonPath("$.content.length()").value(2))
            .andExpect(jsonPath("$.totalElements").value(12))
            .andExpect(jsonPath("$.from").value(11))
            .andExpect(jsonPath("$.to").value(12));
    }

    @Test
    void listRejectsBadPageSizeAndUnknownSortField() throws Exception {
        rawList("size=7").andExpect(status().isBadRequest());
        rawList("sort=password,asc").andExpect(status().isBadRequest());
        rawList("sort=code,sideways").andExpect(status().isBadRequest());
    }

    // ---------- sua ----------

    @Test
    void updateUnusedVoucher() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        admin(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(body(prefix + "A", "FIXED_AMOUNT", "15000", null, "50000", START, END, 20)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.type").value("FIXED_AMOUNT"))
            .andExpect(jsonPath("$.discountValue").value(15000.0))
            .andExpect(jsonPath("$.usageLimit").value(20));
    }

    @Test
    void updateKeepsActiveFlagAndStockWhenOmitted() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 7, 0, false);
        String json = body(prefix + "A", "PERCENT", "20", null, "0", START, END, 99)
            .replace(",\"usageLimit\":99,\"active\":true", "");

        admin(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.discountValue").value(20.0))
            .andExpect(jsonPath("$.usageLimit").value(7))
            .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void updateUsedVoucherIsConflict() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 3, true);

        admin(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(body(prefix + "A", "PERCENT", "50", null, "0", START, END, 10)))
            .andExpect(status().isConflict());

        admin(get(BASE + "/" + id))
            .andExpect(jsonPath("$.discountValue").value(10.0))
            .andExpect(jsonPath("$.usedCount").value(3))
            .andExpect(jsonPath("$.used").value(true));
    }

    @Test
    void updateToExistingCodeIsAllowed() throws Exception {
        insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        long id = insert(prefix + "B", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        admin(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(body(prefix + "A", "PERCENT", "10", null, "0", START, END, 10)))
            .andExpect(status().isOk());
    }

    @Test
    void updateWithInvalidDataIsBadRequestAndUnknownIdIsNotFound() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        admin(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(body(prefix + "A", "PERCENT", "150", null, "0", START, END, 10)))
            .andExpect(status().isBadRequest());
        admin(put(BASE + "/999999999").contentType(MediaType.APPLICATION_JSON)
                .content(body(prefix + "A", "PERCENT", "10", null, "0", START, END, 10)))
            .andExpect(status().isNotFound());
    }

    // ---------- xoa mem, khoi phuc, xoa han ----------

    @Test
    void softDeleteMovesVoucherToTrashAndKeepsItsCode() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        admin(delete(BASE + "/" + id)).andExpect(status().isNoContent());

        list("code=" + prefix).andExpect(jsonPath("$.totalElements").value(0));
        list("code=" + prefix + "&deletedOnly=true")
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].id").value(id));
        admin(get(BASE + "/" + id)).andExpect(status().isNotFound());

        // code duoc phep trung nen xoa mem khong doi ma
        String storedCode = jdbc.queryForObject("select code from vouchers where id = ?", String.class, id);
        assertEquals(prefix + "A", storedCode);
        create(prefix + "A", "PERCENT", "10").andExpect(status().isCreated());
    }

    @Test
    void restoreBringsBackOriginalCode() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        admin(delete(BASE + "/" + id)).andExpect(status().isNoContent());

        admin(post(BASE + "/" + id + "/restore")).andExpect(status().isNoContent());

        admin(get(BASE + "/" + id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(prefix + "A"));
        list("code=" + prefix + "&deletedOnly=true").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void longestCodeCanBeSoftDeletedAndRestored() throws Exception {
        // 30 ky tu la dai nhat Admin nhap duoc
        String code = prefix + "X".repeat(30 - prefix.length());
        long id = insert(code, "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        admin(delete(BASE + "/" + id)).andExpect(status().isNoContent());
        assertEquals(code,
            jdbc.queryForObject("select code from vouchers where id = ?", String.class, id));

        admin(post(BASE + "/" + id + "/restore")).andExpect(status().isNoContent());
        admin(get(BASE + "/" + id)).andExpect(jsonPath("$.code").value(code));
    }

    @Test
    void restoreSucceedsEvenWhenCodeWasReusedMeanwhile() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        admin(delete(BASE + "/" + id)).andExpect(status().isNoContent());
        create(prefix + "A", "PERCENT", "10").andExpect(status().isCreated());

        admin(post(BASE + "/" + id + "/restore")).andExpect(status().isNoContent());
        assertEquals(2, jdbc.queryForObject(
            "select count(*) from vouchers where code = ? and deleted_at is null", Integer.class, prefix + "A"));
    }

    @Test
    void restoreOfVoucherNotInTrashIsNotFound() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        admin(post(BASE + "/" + id + "/restore")).andExpect(status().isNotFound());
    }

    @Test
    void permanentDeleteOnlyWorksFromTrash() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        admin(delete(BASE + "/" + id + "/permanent")).andExpect(status().isNotFound());
        assertEquals(1,
            jdbc.queryForObject("select count(*) from vouchers where id = ?", Integer.class, id));

        admin(delete(BASE + "/" + id)).andExpect(status().isNoContent());
        admin(delete(BASE + "/" + id + "/permanent")).andExpect(status().isNoContent());
        assertEquals(0,
            jdbc.queryForObject("select count(*) from vouchers where id = ?", Integer.class, id));
    }

    @Test
    void permanentDeleteIsConflictWhenAnOrderUsesTheVoucher() throws Exception {
        long id = insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 1, true);
        insertOrderUsing(id);
        admin(delete(BASE + "/" + id)).andExpect(status().isNoContent());

        admin(delete(BASE + "/" + id + "/permanent")).andExpect(status().isConflict());

        assertEquals(1,
            jdbc.queryForObject("select count(*) from vouchers where id = ?", Integer.class, id));
    }

    // ---------- phan quyen ----------

    @Test
    void customerAndStaffCannotUseVoucherApi() throws Exception {
        for (String role : new String[] {"CUSTOMER", "STAFF"}) {
            mvc.perform(get(BASE).with(user("someone@example.test").roles(role)))
                .andExpect(status().isForbidden());
            mvc.perform(post(BASE).with(user("someone@example.test").roles(role)).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body(prefix + "A", "PERCENT", "10", null, "0", START, END, 10)))
                .andExpect(status().isForbidden());
        }
        assertEquals(0,
            jdbc.queryForObject("select count(*) from vouchers where code = ?", Integer.class, prefix + "A"));
    }

    @Test
    void changingVouchersRequiresCsrfToken() throws Exception {
        mvc.perform(post(BASE).with(user("admin@example.test").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(prefix + "A", "PERCENT", "10", null, "0", START, END, 10)))
            .andExpect(status().isForbidden());
    }

    @Test
    void listShowsAllMatchingCodes() throws Exception {
        insert(prefix + "A", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);
        insert(prefix + "B", "PERCENT", "10", null, "0", "2030-01-01", "2030-12-31", 10, 0, true);

        list("code=" + prefix + "&sort=code,asc")
            .andExpect(jsonPath("$.content[*].code").value(hasItems(prefix + "A", prefix + "B")));
    }

    // ---------- ham tro giup ----------

    private ResultActions admin(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user("admin@example.test").roles("ADMIN")).with(csrf()));
    }

    private ResultActions list(String query) throws Exception {
        return rawList(query).andExpect(status().isOk());
    }

    private ResultActions rawList(String query) throws Exception {
        return admin(get(BASE + "?" + query));
    }

    private ResultActions create(String code, String type, String value) throws Exception {
        return admin(post(BASE).contentType(MediaType.APPLICATION_JSON)
            .content(body(code, type, value, null, "0", START, END, 10)));
    }

    /** JSON request; tham so null thi bo qua truong do. */
    private static String body(String code, String type, String discountValue, String maxDiscount,
                               String minOrder, String start, String end, int usageLimit) {
        StringBuilder json = new StringBuilder("{");
        json.append("\"code\":\"").append(code).append("\",");
        if (type != null) {
            json.append("\"type\":\"").append(type).append("\",");
        }
        json.append("\"discountValue\":").append(discountValue).append(",");
        if (maxDiscount != null) {
            json.append("\"maxDiscountAmount\":").append(maxDiscount).append(",");
        }
        json.append("\"minOrderAmount\":").append(minOrder).append(",");
        json.append("\"startDate\":\"").append(start).append("\",");
        json.append("\"endDate\":\"").append(end).append("\",");
        json.append("\"usageLimit\":").append(usageLimit).append(",");
        json.append("\"active\":true}");
        return json.toString();
    }

    /** Chen thang bang SQL de dat duoc used_count, is_active va ngay bat ky. */
    private long insert(String code, String type, String value, String maxDiscount, String minOrder,
                        String startDay, String endDay, int usageLimit, int usedCount, boolean active) {
        jdbc.update("""
            insert into vouchers (created_at, code, type, discount_value, max_discount_amount,
                                  min_order_amount, start_date, end_date, usage_limit, used_count, is_active)
            values (now(6), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            code, type, value, maxDiscount, minOrder,
            Timestamp.from(Instant.parse(startDay + "T00:00:00Z")),
            Timestamp.from(Instant.parse(endDay + "T00:00:00Z")),
            usageLimit, usedCount, active);
        return jdbc.queryForObject("select id from vouchers where code = ?", Long.class, code);
    }

    /** Tao mot don hang tham chieu voucher, de thu xoa han bi chan boi khoa ngoai. */
    private void insertOrderUsing(long voucherId) {
        String unique = UUID.randomUUID().toString().replace("-", "");
        User owner = new User();
        owner.setEmail("voucher-" + unique + "@example.test");
        owner.setPhone(unique.substring(0, 20));
        owner.setPasswordHash("not-used-in-this-test");
        owner.setEmailVerified(true);
        userId = userRepo.save(owner).getId();

        jdbc.update("""
            insert into orders (created_at, status, user_id, total_amount, discount_amount, shipping_address_text,
                                payment_method, shipping_discount, shipping_fee, voucher_id)
            values (now(6), 'PENDING_CONFIRMATION', ?, 100000, 10000, 'Test address', 'COD', 0, 30000, ?)
            """, userId, voucherId);
    }
}
