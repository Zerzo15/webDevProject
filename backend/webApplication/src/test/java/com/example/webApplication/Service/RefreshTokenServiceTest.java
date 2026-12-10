package com.example.webApplication.Service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.webApplication.Configuration.HashConfiguration;
import com.example.webApplication.Dto.RefreshTokenRequest;
import com.example.webApplication.Dto.TokenRespond;
import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.RefreshToken;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Exception.RefreshTokenException;
import com.example.webApplication.Repository.RefreshTokenRepo;
import com.example.webApplication.Repository.UserRepo;

class RefreshTokenServiceTest {

    private RefreshTokenRepo refreshRepo;
    private UserRepo userRepo;
    private JWTService jwtService;
    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        refreshRepo = mock(RefreshTokenRepo.class);
        userRepo = mock(UserRepo.class);
        jwtService = mock(JWTService.class);
        service = new RefreshTokenService(refreshRepo, userRepo, jwtService);
        ReflectionTestUtils.setField(service, "refreshExpired", 604_800_000L);
    }

    @Test
    void doesNotRotateTokenWithinGraceWindow() {
        User user = activeUser(1L, "customer@welo.vn");
        RefreshToken token = new RefreshToken(user, HashConfiguration.hash("raw-token"), Instant.now().plusSeconds(3600));
        token.setCreatedAt(Instant.now().minusSeconds(10));

        when(refreshRepo.findByTokenHash(HashConfiguration.hash("raw-token"))).thenReturn(Optional.of(token));
        when(jwtService.generateToken("customer@welo.vn", "CUSTOMER")).thenReturn("new-access");

        TokenRespond respond = service.refreshToken(new RefreshTokenRequest("raw-token"));

        assertEquals("new-access", respond.accessToken());
        assertEquals("raw-token", respond.refreshToken());
        assertFalse(token.isRevoked());
        verify(refreshRepo, never()).save(any());
    }

    @Test
    void rotatesTokenOutsideGraceWindow() {
        User user = activeUser(1L, "customer@welo.vn");
        RefreshToken token = new RefreshToken(user, HashConfiguration.hash("old-token"), Instant.now().plusSeconds(3600));
        token.setCreatedAt(Instant.now().minusSeconds(120));

        when(refreshRepo.findByTokenHash(HashConfiguration.hash("old-token"))).thenReturn(Optional.of(token));
        when(userRepo.findByEmail("customer@welo.vn")).thenReturn(Optional.of(user));
        when(jwtService.generateToken("customer@welo.vn", "CUSTOMER")).thenReturn("new-access");

        TokenRespond respond = service.refreshToken(new RefreshTokenRequest("old-token"));

        assertEquals("new-access", respond.accessToken());
        assertNotEquals("old-token", respond.refreshToken());
        assertTrue(token.isRevoked());
        verify(refreshRepo).save(token);
    }

    @Test
    void revokedTokenWithRecentActiveSiblingDoesNotRevokeAllUserTokens() {
        User user = activeUser(1L, "customer@welo.vn");
        RefreshToken revoked = new RefreshToken(user, HashConfiguration.hash("race-token"), Instant.now().plusSeconds(3600));
        revoked.setRevoked(true);

        when(refreshRepo.findByTokenHash(HashConfiguration.hash("race-token"))).thenReturn(Optional.of(revoked));
        when(refreshRepo.existsByUser_IdAndRevokedFalseAndCreatedAtAfter(eq(1L), any(Instant.class))).thenReturn(true);

        assertThrows(RefreshTokenException.class, () -> service.refreshToken(new RefreshTokenRequest("race-token")));
        verify(refreshRepo, never()).revokeAllByUserId(any());
    }

    @Test
    void revokedTokenWithoutRecentActiveSiblingRevokesAllUserTokens() {
        User user = activeUser(1L, "customer@welo.vn");
        RefreshToken revoked = new RefreshToken(user, HashConfiguration.hash("stolen-token"), Instant.now().plusSeconds(3600));
        revoked.setRevoked(true);

        when(refreshRepo.findByTokenHash(HashConfiguration.hash("stolen-token"))).thenReturn(Optional.of(revoked));
        when(refreshRepo.existsByUser_IdAndRevokedFalseAndCreatedAtAfter(eq(1L), any(Instant.class))).thenReturn(false);

        assertThrows(RefreshTokenException.class, () -> service.refreshToken(new RefreshTokenRequest("stolen-token")));
        verify(refreshRepo).revokeAllByUserId(1L);
    }

    private static User activeUser(long id, String email) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setRole(UserRoleStatus.CUSTOMER);
        user.setAccountStatus(AccountStatus.ACTIVE);
        return user;
    }
}
