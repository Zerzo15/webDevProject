package com.example.webApplication.Controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.example.webApplication.Entity.User;
import com.example.webApplication.Repository.UserRepo;

/** Vi voucher: goi that qua bo loc bao mat, tren MySQL that. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VoucherWalletApiTest {

    private static final String BASE = "/api/vouchers";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepo userRepo;

    private final List<Long> userIds = new ArrayList<>();
    private String prefix;
    private String an;
    private String binh;

    @BeforeEach
    void setUp() {
        prefix = "W" + UUID.randomUUID().toString().replace("-", "").substring(0, 7).toUpperCase();
        an = customer();
        binh = customer();
    }

    @AfterEach
    void cleanUp() {
        userIds.forEach(id -> jdbc.update("delete from users where id = ?", id));
        jdbc.update("delete from vouchers where code like ?", "%" + prefix + "%");
    }

    @Test
    void claimingMarksVoucherAsClaimedAndPutsItInWallet() throws Exception {
        long id = voucher("A", 100);
        available(an).andExpect(jsonPath(claimedFlag("A")).value(hasItem(false)));

        claim(an, id)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value(prefix + "A"))
            .andExpect(jsonPath("$.usable").value(true))
            .andExpect(jsonPath("$.createdBy").doesNotExist());

        available(an).andExpect(jsonPath(claimedFlag("A")).value(hasItem(true)));
        available(binh).andExpect(jsonPath(claimedFlag("A")).value(hasItem(false)));
        mine(an).andExpect(jsonPath("$[*].code").value(hasItem(prefix + "A")));
        assertThat(claimedCount(id)).isEqualTo(1);
    }

    @Test
    void eachCustomerOwnsASeparateCopy() throws Exception {
        long id = voucher("A", 100);
        claim(an, id).andExpect(status().isCreated());
        claim(binh, id).andExpect(status().isCreated());

        markUsed(an, id);

        mine(an).andExpect(jsonPath("$.length()").value(0));
        mine(binh).andExpect(jsonPath("$[*].code").value(hasItem(prefix + "A")));
        assertThat(claimedCount(id)).isEqualTo(2);
    }

    @Test
    void walletShowsOnlyOwnCopies() throws Exception {
        claim(an, voucher("A", 10)).andExpect(status().isCreated());

        mine(binh).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void secondClaimIsConflictAndTakesNoStock() throws Exception {
        long id = voucher("A", 10);
        claim(an, id).andExpect(status().isCreated());

        claim(an, id).andExpect(status().isConflict());

        assertThat(claimedCount(id)).isEqualTo(1);
    }

    @Test
    void doubleClickGivesOnlyOneCopy() throws Exception {
        long id = voucher("A", 10);

        assertThat(claimAtTheSameTime(id, an, an)).containsExactly(201, 409);

        assertThat(claimedCount(id)).isEqualTo(1);
        assertThat(copies(id)).isEqualTo(1);
    }

    @Test
    void lastCopyGoesToExactlyOneCustomer() throws Exception {
        long id = voucher("A", 1);

        assertThat(claimAtTheSameTime(id, an, binh)).containsExactly(201, 409);

        assertThat(claimedCount(id)).isEqualTo(1);
        assertThat(copies(id)).isEqualTo(1);
    }

    @Test
    void unavailableVouchersAreHiddenAndCannotBeClaimed() throws Exception {
        long inactive = voucher("OFF", 10, false, Duration.ofDays(-1), Duration.ofDays(30));
        long expired = voucher("OLD", 10, true, Duration.ofDays(-30), Duration.ofDays(-2));
        long future = voucher("NEW", 10, true, Duration.ofDays(2), Duration.ofDays(30));
        long empty = voucher("OUT", 1);
        claim(binh, empty).andExpect(status().isCreated());

        for (long id : new long[] {inactive, expired, future, empty}) {
            claim(an, id).andExpect(status().isConflict());
        }
        for (String suffix : new String[] {"OFF", "OLD", "NEW", "OUT"}) {
            available(an).andExpect(jsonPath("$[*].code").value(not(hasItem(prefix + suffix))));
        }
        mine(an).andExpect(jsonPath("$.length()").value(0));
        // Het kho nhung Binh da nhan thi Binh van thay, voi chu "Da nhan"
        available(binh).andExpect(jsonPath(claimedFlag("OUT")).value(hasItem(true)));
    }

    @Test
    void expiredCopyStaysInWalletButIsNotUsable() throws Exception {
        long id = voucher("A", 10);
        claim(an, id).andExpect(status().isCreated());
        jdbc.update("update vouchers set start_date = ?, end_date = ? where id = ?",
            at(Duration.ofDays(-30)), at(Duration.ofDays(-2)), id);

        mine(an)
            .andExpect(jsonPath("$[0].code").value(prefix + "A"))
            .andExpect(jsonPath("$[0].usable").value(false));
    }

    @Test
    void unknownOrDeletedVoucherIsNotFound() throws Exception {
        long id = voucher("A", 10);
        admin(delete("/api/admin/vouchers/" + id)).andExpect(status().isNoContent());

        claim(an, id).andExpect(status().isNotFound());
        claim(an, 999999999L).andExpect(status().isNotFound());
    }

    @Test
    void deletingAClaimedVoucherRemovesItFromWallets() throws Exception {
        long id = voucher("A", 10);
        claim(an, id).andExpect(status().isCreated());

        admin(delete("/api/admin/vouchers/" + id)).andExpect(status().isNoContent());
        mine(an).andExpect(jsonPath("$.length()").value(0));

        admin(delete("/api/admin/vouchers/" + id + "/permanent")).andExpect(status().isNoContent());
        assertThat(copies(id)).isZero();
    }

    @Test
    void adminCannotEditAClaimedVoucher() throws Exception {
        long id = voucher("A", 10);
        claim(an, id).andExpect(status().isCreated());

        admin(put("/api/admin/vouchers/" + id).contentType(MediaType.APPLICATION_JSON).content("""
                {"code":"%sA","type":"PERCENT","discountValue":50,
                 "startDate":"2030-01-01T00:00:00Z","endDate":"2030-12-31T00:00:00Z"}
                """.formatted(prefix)))
            .andExpect(status().isConflict());

        admin(get("/api/admin/vouchers/" + id))
            .andExpect(jsonPath("$.claimedCount").value(1))
            .andExpect(jsonPath("$.discountValue").value(10.0));
    }

    @Test
    void onlyCustomersWithCsrfTokenCanClaim() throws Exception {
        long id = voucher("A", 10);

        mvc.perform(post(BASE + "/" + id + "/claim").with(user("admin@example.test").roles("ADMIN")).with(csrf()))
            .andExpect(status().isForbidden());
        mvc.perform(post(BASE + "/" + id + "/claim").with(user(an).roles("CUSTOMER")))
            .andExpect(status().isForbidden());

        assertThat(claimedCount(id)).isZero();
    }

    // ---------- ham tro giup ----------

    private String customer() {
        String unique = UUID.randomUUID().toString().replace("-", "");
        User user = new User();
        user.setEmail("wallet-" + unique + "@example.test");
        user.setPhone(unique.substring(0, 20));
        user.setPasswordHash("not-used-in-this-test");
        user.setEmailVerified(true);
        userIds.add(userRepo.save(user).getId());
        return user.getEmail();
    }

    private long voucher(String suffix, int stock) {
        return voucher(suffix, stock, true, Duration.ofDays(-1), Duration.ofDays(30));
    }

    private long voucher(String suffix, int stock, boolean active, Duration startsIn, Duration endsIn) {
        jdbc.update("""
            insert into vouchers (created_at, code, type, discount_value, min_order_amount,
                                  start_date, end_date, usage_limit, used_count, is_active)
            values (now(6), ?, 'PERCENT', 10, 0, ?, ?, ?, 0, ?)
            """, prefix + suffix, at(startsIn), at(endsIn), stock, active);
        return jdbc.queryForObject("select id from vouchers where code = ?", Long.class, prefix + suffix);
    }

    private static Timestamp at(Duration fromNow) {
        return Timestamp.from(Instant.now().plus(fromNow));
    }

    private ResultActions claim(String email, long voucherId) throws Exception {
        return mvc.perform(post(BASE + "/" + voucherId + "/claim")
            .with(user(email).roles("CUSTOMER")).with(csrf()));
    }

    private ResultActions available(String email) throws Exception {
        return mvc.perform(get(BASE + "/available").with(user(email).roles("CUSTOMER")))
            .andExpect(status().isOk());
    }

    private String claimedFlag(String suffix) {
        return "$[?(@.code=='" + prefix + suffix + "')].claimed";
    }

    private ResultActions mine(String email) throws Exception {
        return mvc.perform(get(BASE + "/mine").with(user(email).roles("CUSTOMER")))
            .andExpect(status().isOk());
    }

    private ResultActions admin(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        return mvc.perform(request.with(user("admin@example.test").roles("ADMIN")).with(csrf()));
    }

    /** Hai yeu cau cung xuat phat; tra ve hai ma HTTP da sap xep. */
    private List<Integer> claimAtTheSameTime(long voucherId, String first, String second) throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (String email : new String[] {first, second}) {
                Callable<Integer> task = () -> {
                    go.await();
                    return claim(email, voucherId).andReturn().getResponse().getStatus();
                };
                results.add(pool.submit(task));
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

    private void markUsed(String email, long voucherId) {
        jdbc.update("""
            update user_vouchers set used_at = now(6)
            where voucher_id = ? and user_id = (select id from users where email = ?)
            """, voucherId, email);
    }

    private int claimedCount(long voucherId) {
        return jdbc.queryForObject("select claimed_count from vouchers where id = ?", Integer.class, voucherId);
    }

    private int copies(long voucherId) {
        return jdbc.queryForObject("select count(*) from user_vouchers where voucher_id = ?", Integer.class, voucherId);
    }
}
