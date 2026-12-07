package com.example.webApplication.Controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Repository.UserRepo;
import com.example.webApplication.Service.AdminUserService;

/**
 * Verifies that a permanent delete relies on the schema's ON DELETE CASCADE
 * rules and removes every dependent row of a soft-deleted user.
 */
@SpringBootTest
@ActiveProfiles("test")
class AdminUserCascadeDeleteTest {

    @Autowired
    private AdminUserService adminUserService;

    @Autowired
    private UserRepo userRepo;

    @Autowired
    private JdbcTemplate jdbc;

    private Long userId;

    @AfterEach
    void cleanUp() {
        if (userId != null) {
            jdbc.update("DELETE FROM users WHERE id = ?", userId);
        }
    }

    @Test
    void hardDeleteRemovesAllDependentRows() {
        User user = new User();
        user.setEmail("it-cascade-" + UUID.randomUUID() + "@example.test");
        user.setPhone("08" + String.format("%08d", Math.abs(System.nanoTime() % 100_000_000L)));
        user.setFullName("Cascade Customer");
        user.setPasswordHash("{noop}unused");
        user.setRole(UserRoleStatus.CUSTOMER);
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerified(true);
        user = userRepo.saveAndFlush(user);
        userId = user.getId();

        jdbc.update(
            "INSERT INTO body_profile (gender, user_id) VALUES ('FEMALE', ?)", userId);
        jdbc.update(
            "INSERT INTO carts (created_at, user_id) VALUES (NOW(6), ?)", userId);
        jdbc.update(
            "INSERT INTO otp_codes (code, created_at, email, expires_at, used, user_id) "
                + "VALUES ('ABC123', NOW(6), ?, DATE_ADD(NOW(6), INTERVAL 5 MINUTE), 0, ?)",
            user.getEmail(), userId);
        jdbc.update(
            "INSERT INTO refresh_tokens (created_at, expires_at, revoked, token_hash, user_id) "
                + "VALUES (NOW(6), DATE_ADD(NOW(6), INTERVAL 7 DAY), 0, ?, ?)",
            UUID.randomUUID().toString(), userId);
        jdbc.update(
            "INSERT INTO orders (status, user_id, created_at, shipping_address_text, "
                + "total_amount, discount_amount, payment_method, shipping_discount, shipping_fee) "
                + "VALUES ('PENDING_CONFIRMATION', ?, NOW(6), 'Test address', 0, 0, 'COD', 0, 0)",
            userId);

        adminUserService.softDelete(userId, "system");
        adminUserService.hardDelete(userId);

        Integer remainingUsers = jdbc.queryForObject(
            "SELECT COUNT(*) FROM users WHERE id = ?", Integer.class, userId);
        assertThat(remainingUsers).isZero();
        assertThat(countFor("body_profile")).isZero();
        assertThat(countFor("carts")).isZero();
        assertThat(countFor("otp_codes")).isZero();
        assertThat(countFor("refresh_tokens")).isZero();
        assertThat(countFor("orders")).isZero();
    }

    private int countFor(String table) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM " + table + " WHERE user_id = ?",
            Integer.class,
            userId);
        return count == null ? 0 : count;
    }
}
