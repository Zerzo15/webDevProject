package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.webApplication.Dto.ChangePasswordRequest;
import com.example.webApplication.Dto.ProfileResponse;
import com.example.webApplication.Dto.UpdateProfileRequest;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Exception.InvalidPasswordChangeException;
import com.example.webApplication.Exception.InvalidProfileException;
import com.example.webApplication.Repository.UserRepo;

@ExtendWith(MockitoExtension.class)
class UserServiceProfileTest {
    @Mock
    private UserRepo userRepo;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private JWTService jwtService;

    @Mock
    private org.springframework.security.authentication.AuthenticationManager authenticationManager;

    @Mock
    private OtpService otpService;

    private UserService userService;
    private User user;

    @BeforeEach
    void setUp() {
        userService = new UserService(
            userRepo,
            jwtService,
            authenticationManager,
            refreshTokenService,
            passwordEncoder,
            otpService
        );

        user = new User();
        user.setId(7L);
        user.setEmail("customer@example.com");
        user.setPhone("0912345678");
        user.setFullName("Old Name");
        user.setPasswordHash("old-hash");
        user.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Test
    void returnsCurrentProfileWithoutPassword() {
        when(userRepo.findByEmail("customer@example.com")).thenReturn(Optional.of(user));

        ProfileResponse result = userService.getCurrentProfile("customer@example.com");

        assertThat(result.id()).isEqualTo(7L);
        assertThat(result.email()).isEqualTo("customer@example.com");
        assertThat(result.fullName()).isEqualTo("Old Name");
    }

    @Test
    void updatesOnlyPermittedProfileFields() {
        when(userRepo.findByEmail("customer@example.com")).thenReturn(Optional.of(user));
        when(userRepo.existsByPhoneAndIdNot("0987654321", 7L)).thenReturn(false);
        when(userRepo.save(user)).thenReturn(user);

        ProfileResponse result = userService.updateCurrentProfile(
            "customer@example.com",
            new UpdateProfileRequest("New Name", "0987654321")
        );

        assertThat(result.fullName()).isEqualTo("New Name");
        assertThat(result.phone()).isEqualTo("0987654321");
        assertThat(user.getPasswordHash()).isEqualTo("old-hash");
    }

    @Test
    void rejectsInvalidPhone() {
        when(userRepo.findByEmail("customer@example.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userService.updateCurrentProfile(
            "customer@example.com",
            new UpdateProfileRequest("New Name", "not-a-phone")
        )).isInstanceOf(InvalidProfileException.class);
    }

    @Test
    void changesPasswordAndRevokesAllRefreshSessions() {
        when(userRepo.findByEmail("customer@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old-password", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("new-password", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("new-password")).thenReturn("new-hash");
        when(userRepo.save(user)).thenReturn(user);

        userService.changePassword(
            "customer@example.com",
            new ChangePasswordRequest("old-password", "new-password", "new-password")
        );

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        verify(refreshTokenService).revokeAllByUser(7L);
    }

    @Test
    void rejectsWrongCurrentPassword() {
        when(userRepo.findByEmail("customer@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "old-hash")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword(
            "customer@example.com",
            new ChangePasswordRequest("wrong-password", "new-password", "new-password")
        )).isInstanceOf(InvalidPasswordChangeException.class);
    }

    @Test
    void rejectsMismatchedNewPasswordsBeforeLoadingUser() {
        assertThatThrownBy(() -> userService.changePassword(
            "customer@example.com",
            new ChangePasswordRequest("old-password", "new-password", "different-password")
        )).isInstanceOf(InvalidPasswordChangeException.class);
    }
}
