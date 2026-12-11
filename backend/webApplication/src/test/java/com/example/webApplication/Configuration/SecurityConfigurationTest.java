package com.example.webApplication.Configuration;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import javax.sql.DataSource;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.webApplication.Controller.AdminOrderController;
import com.example.webApplication.Controller.AdminUserController;
import com.example.webApplication.Controller.HealthController;
import com.example.webApplication.Controller.ProductImageController;
import com.example.webApplication.Controller.SpaForwardController;
import com.example.webApplication.Controller.UserController;
import com.example.webApplication.Dto.AdminUserResponse;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Dto.ProfileResponse;
import com.example.webApplication.Dto.RefreshTokenRequest;
import com.example.webApplication.Dto.TokenRespond;
import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Exception.EmailNotVerifyException;
import com.example.webApplication.Exception.TooManyRequestsException;
import com.example.webApplication.Filter.JWTFilter;
import com.example.webApplication.Service.AdminUserService;
import com.example.webApplication.Service.ImageStorageService;
import com.example.webApplication.Service.JWTService;
import com.example.webApplication.Service.LoginRateLimiter;
import com.example.webApplication.Service.MyUserDetailsService;
import com.example.webApplication.Service.OtpService;
import com.example.webApplication.Service.RefreshTokenService;
import com.example.webApplication.Service.UserService;
import com.example.webApplication.Service.order.AdminOrderQueryService;
import com.example.webApplication.Service.order.OrderCancellationService;
import com.example.webApplication.Service.order.OrderPaymentService;
import com.example.webApplication.Service.order.OrderProgressService;

@WebMvcTest(
    controllers = {
        HealthController.class,
        UserController.class,
        AdminOrderController.class,
        AdminUserController.class,
        ProductImageController.class,
        SpaForwardController.class
    },
    excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = AuditConfiguration.class)
)
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "spring.flyway.enabled=false",
    "SPRING_DATASOURCE_PASSWORD=unused"
})
@Import({ SecurityConfiguration.class, JWTFilter.class })
class SecurityConfigurationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DataSource dataSource;

    @MockitoBean
    private MyUserDetailsService myUserDetailsService;

    @MockitoBean
    private JWTService jwtService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private RefreshTokenService refreshTokenService;

    @MockitoBean
    private OtpService otpService;

    @MockitoBean
    private AdminUserService adminUserService;

    @MockitoBean
    private LoginRateLimiter loginRateLimiter;

    @MockitoBean
    private ImageStorageService imageStorageService;

    @MockitoBean
    private OrderProgressService orderProgressService;

    @MockitoBean
    private OrderCancellationService orderCancellationService;

    @MockitoBean
    private AdminOrderQueryService adminOrderQueryService;

    @MockitoBean
    private OrderPaymentService orderPaymentService;

    @Test
    void healthEndpointChecksDatabaseAndOmitsDocumentCsp() throws Exception {
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet resultSet = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement("SELECT 1")).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true);

        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.database").value("UP"))
            .andExpect(header().doesNotExist("Content-Security-Policy"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void healthEndpointReturnsServiceUnavailableWhenDatabaseFails() throws Exception {
        when(dataSource.getConnection()).thenThrow(new SQLException("DB down"));

        mockMvc.perform(get("/api/health"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.status").value("DOWN"))
            .andExpect(jsonPath("$.database").value("DOWN"));
    }

    @Test
    void unauthenticatedProfileRequestReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/user/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void jwtAuthenticatedCustomerCanReadOwnProfileThroughJwtFilter() throws Exception {
        UserDetails customer = User.withUsername("customer@welo.vn")
            .password("unused")
            .roles("CUSTOMER")
            .build();
        when(jwtService.extractUserName("valid-token")).thenReturn("customer@welo.vn");
        when(myUserDetailsService.loadUserByUsername("customer@welo.vn")).thenReturn(customer);
        when(jwtService.validateToken("valid-token", customer)).thenReturn(true);
        when(userService.getCurrentProfile("customer@welo.vn")).thenReturn(
            new ProfileResponse(1L, "customer@welo.vn", "0901234567", "Khach Hang",
                UserRoleStatus.CUSTOMER, AccountStatus.ACTIVE, true, Instant.now())
        );

        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer valid-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("customer@welo.vn"));
    }

    @Test
    void customerAndStaffAreForbiddenFromAdminUsersEndpoint() throws Exception {
        mockMvc.perform(get("/api/admin/users").with(user("customer@welo.vn").roles("CUSTOMER")))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/users").with(user("staff@welo.vn").roles("STAFF")))
            .andExpect(status().isForbidden());
    }

    @Test
    void staffAndAdminCanAccessAdminOrdersEndpointWhileCustomerIsForbidden() throws Exception {
        mockMvc.perform(post("/api/admin/orders/1/transitions")
                .with(user("customer@welo.vn").roles("CUSTOMER"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"to\":\"AWAITING_PICKUP\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/orders/1/transitions")
                .with(user("staff@welo.vn").roles("STAFF"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"to\":\"AWAITING_PICKUP\"}"))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/orders/1/receive-return")
                .with(user("staff@welo.vn").roles("STAFF"))
                .with(csrf()))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/orders/1/transitions")
                .with(user("admin@welo.vn").roles("ADMIN"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"to\":\"AWAITING_PICKUP\"}"))
            .andExpect(status().isOk());
    }

    @Test
    void staffPassesInventoryRuleButStaysOutOfOtherAdminAreas() throws Exception {
        // Chi xet luat URL: lop test nay khong nap controller ton kho nen qua duoc cong la 404
        mockMvc.perform(get("/api/admin/inventory/1/adjustments")
                .with(user("staff@welo.vn").roles("STAFF")))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/inventory/1/adjustments")
                .with(user("customer@welo.vn").roles("CUSTOMER")))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/vouchers")
                .with(user("staff@welo.vn").roles("STAFF")))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/products")
                .with(user("staff@welo.vn").roles("STAFF"))
                .with(csrf()))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminCanAccessAndWriteAdminUsersEndpoint() throws Exception {
        when(adminUserService.list(any(), any())).thenReturn(
            PageResponse.from(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0))
        );
        when(adminUserService.create(any())).thenReturn(
            new AdminUserResponse(10L, "new@welo.vn", "0909999999", "New User",
                UserRoleStatus.CUSTOMER, AccountStatus.ACTIVE, true, Instant.now(),
                Instant.now(), "admin@welo.vn", null, null, null)
        );

        mockMvc.perform(get("/api/admin/users").with(user("admin@welo.vn").roles("ADMIN")))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/users")
                .with(user("customer@welo.vn").roles("CUSTOMER"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/users")
                .with(user("admin@welo.vn").roles("ADMIN"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value("new@welo.vn"));
    }

    @Test
    void catalogReadIsPublicAndCatalogWriteRequiresAdmin() throws Exception {
        mockMvc.perform(get("/api/products/1"))
            .andExpect(status().is(not(401)))
            .andExpect(status().is(not(403)));

        mockMvc.perform(post("/api/products")
                .with(user("customer@welo.vn").roles("CUSTOMER"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/products")
                .with(user("admin@welo.vn").roles("ADMIN"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().is(not(401)))
            .andExpect(status().is(not(403)));
    }

    @Test
    void spaDeepLinksArePermittedForwardedAndIncludeCspWithFrameAncestors() throws Exception {
        mockMvc.perform(get("/orders/1"))
            .andExpect(status().isOk())
            .andExpect(forwardedUrl("/index.html"))
            .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")));

        mockMvc.perform(get("/nonexistent-route"))
            .andExpect(status().isOk())
            .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void stateChangingRequestWithoutCsrfIsRejected() throws Exception {
        mockMvc.perform(post("/api/user/me/change-password")
                .with(user("customer@welo.vn").roles("CUSTOMER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"old\",\"newPassword\":\"newPassword123\",\"confirmNewPassword\":\"newPassword123\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/user/me/change-password")
                .with(user("customer@welo.vn").roles("CUSTOMER"))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"old\",\"newPassword\":\"newPassword123\",\"confirmNewPassword\":\"newPassword123\"}"))
            .andExpect(status().isNoContent());
    }

    @Test
    void rateLimitedLoginReturns429WithRetryAfterHeader() throws Exception {
        doThrow(new TooManyRequestsException("Too many failed login attempts. Please try again later.", 120))
            .when(loginRateLimiter).checkAllowed(any());

        mockMvc.perform(post("/api/user/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"customer@welo.vn\",\"password\":\"wrong\"}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().string("Retry-After", "120"))
            .andExpect(jsonPath("$.status").value("429"))
            .andExpect(jsonPath("$.error").value("Too many requests"));
    }

    @Test
    void onlyBadCredentialsCountTowardLoginRateLimit() throws Exception {
        when(userService.loginUser(any()))
            .thenThrow(new EmailNotVerifyException("Verify your email"))
            .thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/api/user/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"unverified@welo.vn\",\"password\":\"correct\"}"))
            .andExpect(status().isForbidden());

        verify(loginRateLimiter, never()).recordFailure(any());

        mockMvc.perform(post("/api/user/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"customer@welo.vn\",\"password\":\"wrong\"}"))
            .andExpect(status().isUnauthorized());

        verify(loginRateLimiter).recordFailure(any());
    }

    @Test
    void anyoneCanListProductImagesWhileOnlyAdminCanWriteThem() throws Exception {
        when(imageStorageService.list(1L)).thenReturn(List.of());

        mockMvc.perform(get("/api/products/1/images"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/products/1/images")
                .with(user("customer@welo.vn").roles("CUSTOMER")))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/products/1/images")
                .with(user("staff@welo.vn").roles("STAFF")))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/products/1/images")
                .with(user("staff@welo.vn").roles("STAFF"))
                .with(csrf()))
            .andExpect(status().isForbidden());

        mockMvc.perform(multipart("/api/products/1/images")
                .with(user("admin@welo.vn").roles("ADMIN"))
                .with(csrf()))
            .andExpect(status().isBadRequest());
    }

    @Test
    void loginSetsPersistentHttpOnlyRefreshCookieWithMaxAge() throws Exception {
        when(userService.loginUser(any())).thenReturn(new TokenRespond("access-jwt", "refresh-raw"));
        when(refreshTokenService.getRefreshTokenTtl()).thenReturn(Duration.ofDays(7));

        mockMvc.perform(post("/api/user/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"customer@welo.vn\",\"password\":\"secret\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").value("access-jwt"))
            .andExpect(jsonPath("$.refreshToken").doesNotExist())
            .andExpect(header().string("Set-Cookie", containsString("refresh_token=refresh-raw")))
            .andExpect(header().string("Set-Cookie", containsString("Max-Age=604800")))
            .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
            .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
            .andExpect(header().string("Set-Cookie", containsString("Path=/api/user")));
    }

    @Test
    void refreshTokenSucceedsWithoutCsrfCookieAndRotatesPersistentCookie() throws Exception {
        when(refreshTokenService.refreshToken(new RefreshTokenRequest("old-refresh")))
            .thenReturn(new TokenRespond("new-access-jwt", "new-refresh"));
        when(refreshTokenService.getRefreshTokenTtl()).thenReturn(Duration.ofDays(7));

        mockMvc.perform(post("/api/user/refresh-token")
                .cookie(new Cookie("refresh_token", "old-refresh")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").value("new-access-jwt"))
            .andExpect(jsonPath("$.refreshToken").doesNotExist())
            .andExpect(header().string("Set-Cookie", containsString("refresh_token=new-refresh")))
            .andExpect(header().string("Set-Cookie", containsString("Max-Age=604800")))
            .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
            .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
            .andExpect(header().string("Set-Cookie", containsString("Path=/api/user")));
    }
}
