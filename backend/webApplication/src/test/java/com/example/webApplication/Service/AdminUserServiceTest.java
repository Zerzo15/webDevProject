package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.webApplication.Dto.AdminUserUpdateRequest;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Exception.UserAdminException;
import com.example.webApplication.Repository.UserRepo;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {
    @Mock
    private UserRepo userRepo;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RefreshTokenService refreshTokenService;

    private AdminUserService service;
    private User onlyAdmin;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(userRepo, passwordEncoder, refreshTokenService);
        onlyAdmin = new User();
        onlyAdmin.setId(1L);
        onlyAdmin.setEmail("admin@example.com");
        onlyAdmin.setRole(UserRoleStatus.ADMIN);
        onlyAdmin.setAccountStatus(AccountStatus.ACTIVE);
    }

    @Test
    void refusesToDemoteTheLastActiveAdmin() {
        when(userRepo.findById(1L)).thenReturn(Optional.of(onlyAdmin));
        when(userRepo.lockByRoleAndAccountStatus(
            UserRoleStatus.ADMIN, AccountStatus.ACTIVE)).thenReturn(List.of(onlyAdmin));

        assertThatThrownBy(() -> service.update(
            1L,
            new AdminUserUpdateRequest(UserRoleStatus.CUSTOMER, AccountStatus.ACTIVE)
        )).isInstanceOf(UserAdminException.class)
          .hasMessageContaining("last active admin");
    }

    @Test
    void returnsAnEmptyPageWhenTheRequestedPageIsOutOfRange() {
        when(userRepo.findAll(any(Specification.class), any(Pageable.class)))
            .thenReturn(Page.empty(PageRequest.of(5, 20)));

        PageResponse<?> response = service.list(
            null, PageRequest.of(5, 20));

        assertThat(response.content()).isEmpty();
        assertThat(response.from()).isZero();
        assertThat(response.to()).isZero();
    }

    @Test
    void returnsAnEmptyPageWhenTheRequestedOffsetExceedsIntegerRange() {
        when(userRepo.findAll(any(Specification.class), any(Pageable.class)))
            .thenReturn(Page.empty(PageRequest.of(Integer.MAX_VALUE, 20)));

        PageResponse<?> response = service.list(
            null, PageRequest.of(Integer.MAX_VALUE, 20));

        assertThat(response.content()).isEmpty();
        assertThat(response.from()).isZero();
        assertThat(response.to()).isZero();
    }

    @Test
    void refusesToHardDeleteAnActiveUser() {
        assertThatThrownBy(() -> service.hardDelete(1L))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessage("User not found");

        verify(userRepo).findDeletedById(1L);
        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void refusesAnEmptyUpdateWithoutRevokingSessions() {
        when(userRepo.findById(1L)).thenReturn(Optional.of(onlyAdmin));

        assertThatThrownBy(() -> service.update(
            1L,
            new AdminUserUpdateRequest(null, null)
        )).isInstanceOf(UserAdminException.class)
          .hasMessageContaining("At least one of");

        verifyNoInteractions(refreshTokenService);
    }

    @Test
    void revokesSessionsWhenAnAccountIsUpdated() {
        when(userRepo.findById(1L)).thenReturn(Optional.of(onlyAdmin));
        User secondAdmin = new User();
        secondAdmin.setId(2L);
        secondAdmin.setEmail("admin2@example.com");
        secondAdmin.setRole(UserRoleStatus.ADMIN);
        secondAdmin.setAccountStatus(AccountStatus.ACTIVE);
        when(userRepo.lockByRoleAndAccountStatus(
            UserRoleStatus.ADMIN, AccountStatus.ACTIVE))
            .thenReturn(List.of(onlyAdmin, secondAdmin));
        when(userRepo.save(onlyAdmin)).thenReturn(onlyAdmin);

        service.update(
            1L,
            new AdminUserUpdateRequest(UserRoleStatus.ADMIN, AccountStatus.LOCKED)
        );

        verify(refreshTokenService).revokeAllByUser(1L);
    }
}
