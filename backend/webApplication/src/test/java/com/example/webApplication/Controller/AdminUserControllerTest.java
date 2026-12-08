package com.example.webApplication.Controller;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Repository.UserRepo;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminUserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepo userRepo;

    @Autowired
    private JdbcTemplate jdbc;

    private User customer;
    private String createdEmail;

    @BeforeEach
    void createCustomer() {
        customer = new User();
        customer.setEmail("it-customer-" + UUID.randomUUID() + "@example.test");
        customer.setPhone(uniquePhone());
        customer.setFullName("Integration Customer");
        customer.setPasswordHash("{noop}unused-in-endpoint-tests");
        customer.setRole(UserRoleStatus.CUSTOMER);
        customer.setAccountStatus(AccountStatus.ACTIVE);
        customer.setEmailVerified(true);
        customer = userRepo.saveAndFlush(customer);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM users WHERE id = ?", customer.getId());
        if (createdEmail != null) {
            jdbc.update("DELETE FROM users WHERE email = ?", createdEmail);
        }
    }

    @Test
    void returnsUnauthorizedWhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "customer@example.test", roles = "CUSTOMER")
    void forbidsCustomers() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "staff@example.test", roles = "STAFF")
    void forbidsStaff() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void listsUsersWithFiltersAndWhitelistedSort() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                .param("keyword", "it-customer")
                .param("role", "CUSTOMER")
                .param("accountStatus", "ACTIVE")
                .param("emailVerified", "true")
                .param("size", "20")
                .param("sort", "createdAt,desc")
                .param("sort", "email,asc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(20))
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void rejectsInvalidPageSize() throws Exception {
        mockMvc.perform(get("/api/admin/users").param("size", "25"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void rejectsNegativePage() throws Exception {
        mockMvc.perform(get("/api/admin/users").param("page", "-1"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void rejectsSortFieldOutsideTheWhitelist() throws Exception {
        mockMvc.perform(get("/api/admin/users").param("sort", "password,asc"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void rejectsMalformedSort() throws Exception {
        mockMvc.perform(get("/api/admin/users").param("sort", "createdAt"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void createsUserWith201() throws Exception {
        createdEmail = "it-created-" + UUID.randomUUID() + "@example.test";

        mockMvc.perform(post("/api/admin/users")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "email": "%s",
                      "phone": "%s",
                      "fullName": "Created User",
                      "password": "Password123",
                      "role": "CUSTOMER"
                    }
                    """.formatted(createdEmail, uniquePhone())))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id", notNullValue()))
            .andExpect(jsonPath("$.email").value(createdEmail));
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void returnsConflictForDuplicateEmail() throws Exception {
        mockMvc.perform(post("/api/admin/users")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "email": "%s",
                      "phone": "%s",
                      "password": "Password123"
                    }
                    """.formatted(customer.getEmail(), uniquePhone())))
            .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void updatesRoleAndStatus() throws Exception {
        mockMvc.perform(patch("/api/admin/users/{id}", customer.getId())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"role": "STAFF", "accountStatus": "LOCKED"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("STAFF"))
            .andExpect(jsonPath("$.accountStatus").value("LOCKED"));
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void rejectsEmptyPatch() throws Exception {
        mockMvc.perform(patch("/api/admin/users/{id}", customer.getId())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void softDeletesUserWith204() throws Exception {
        mockMvc.perform(delete("/api/admin/users/{id}", customer.getId())
                .with(csrf()))
            .andExpect(status().isNoContent());

        Integer deleted = jdbc.queryForObject(
            "SELECT COUNT(*) FROM users WHERE id = ? AND deleted_at IS NOT NULL",
            Integer.class,
            customer.getId());
        org.assertj.core.api.Assertions.assertThat(deleted).isEqualTo(1);

        mockMvc.perform(get("/api/admin/users")
                .param("deletedOnly", "true")
                .param("size", "50")
                .param("sort", "createdAt,desc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void restoresUserWith204() throws Exception {
        jdbc.update(
            "UPDATE users SET deleted_at = NOW(6), deleted_by = 'test', account_status = 'LOCKED' WHERE id = ?",
            customer.getId());

        mockMvc.perform(post("/api/admin/users/{id}/restore", customer.getId())
                .with(csrf()))
            .andExpect(status().isNoContent());

        String deletedAt = jdbc.queryForObject(
            "SELECT deleted_at FROM users WHERE id = ?", String.class, customer.getId());
        org.assertj.core.api.Assertions.assertThat(deletedAt).isNull();
    }

    @Test
    @WithMockUser(username = "admin@example.test", roles = "ADMIN")
    void permanentlyDeletesUserWith204() throws Exception {
        jdbc.update(
            "UPDATE users SET deleted_at = NOW(6), deleted_by = 'test', account_status = 'LOCKED' WHERE id = ?",
            customer.getId());

        mockMvc.perform(delete("/api/admin/users/{id}/permanent", customer.getId())
                .with(csrf()))
            .andExpect(status().isNoContent());

        Integer remaining = jdbc.queryForObject(
            "SELECT COUNT(*) FROM users WHERE id = ?", Integer.class, customer.getId());
        org.assertj.core.api.Assertions.assertThat(remaining).isZero();
    }

    private static String uniquePhone() {
        return "09" + String.format("%08d", Math.abs(System.nanoTime() % 100_000_000L));
    }
}
