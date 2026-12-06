package com.example.webApplication.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.AdminUserCreateRequest;
import com.example.webApplication.Dto.AdminUserFilter;
import com.example.webApplication.Dto.AdminUserResponse;
import com.example.webApplication.Dto.AdminUserUpdateRequest;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.User;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Exception.UserAdminException;
import com.example.webApplication.Exception.UserAlreadyExistsException;
import com.example.webApplication.Repository.UserRepo;

@Service
public class AdminUserService {
    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN =
        Pattern.compile("^\\+?[0-9]{9,15}$");

    private final UserRepo userRepo;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    public AdminUserService(
            UserRepo userRepo,
            PasswordEncoder passwordEncoder,
            RefreshTokenService refreshTokenService) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> list(AdminUserFilter filter, Pageable pageable) {
        AdminUserFilter safeFilter = filter == null
            ? new AdminUserFilter(null, null, null, null, null, null, false)
            : filter;

        List<User> all = safeFilter.deletedOnly()
            ? userRepo.findDeletedUsers(
                safeFilter.normalizedKeyword(),
                enumName(safeFilter.role()),
                enumName(safeFilter.accountStatus()),
                safeFilter.emailVerified(),
                safeFilter.createdFrom(),
                safeFilter.createdTo())
            : userRepo.findAll().stream()
                .filter(user -> matches(user, safeFilter))
                .toList();

        int start = Math.min((int) pageable.getOffset(), all.size());
        int end = Math.min(start + pageable.getPageSize(), all.size());
        List<AdminUserResponse> content = all.subList(start, end).stream()
            .map(this::toResponse)
            .toList();
        Page<AdminUserResponse> page = new PageImpl<>(content, pageable, all.size());
        return PageResponse.from(page);
    }

    @Transactional
    public AdminUserResponse create(AdminUserCreateRequest request) {
        if (request == null || isBlank(request.email()) || isBlank(request.password())) {
            throw new UserAdminException("Email and password are required");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new UserAdminException("Invalid email format");
        }
        if (request.password().length() <= 8) {
            throw new UserAdminException("Password must be longer than 8 characters");
        }
        if (userRepo.existsByEmail(email)) {
            throw new UserAlreadyExistsException("Email is already in use");
        }

        String phone = normalizePhone(request.phone());
        if (phone == null) {
            throw new UserAdminException("Provide a valid phone number");
        }
        if (userRepo.existsByPhone(phone)) {
            throw new UserAlreadyExistsException("Phone number is already in use");
        }

        User user = new User();
        user.setEmail(email);
        user.setPhone(phone);
        user.setFullName(normalizeName(request.fullName()));
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role() == null ? UserRoleStatus.CUSTOMER : request.role());
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerified(true);
        try {
            return toResponse(userRepo.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            throw new UserAlreadyExistsException("Email or phone number is already in use");
        }
    }

    @Transactional
    public AdminUserResponse update(Long id, AdminUserUpdateRequest request) {
        User user = activeUser(id);
        if (request == null) {
            throw new UserAdminException("Update request is required");
        }

        UserRoleStatus nextRole = request.role() == null ? user.getRole() : request.role();
        AccountStatus nextStatus = request.accountStatus() == null
            ? user.getAccountStatus()
            : request.accountStatus();
        protectLastAdmin(user, nextRole, nextStatus);

        user.setRole(nextRole);
        user.setAccountStatus(nextStatus);
        User saved = userRepo.save(user);
        refreshTokenService.revokeAllByUser(saved.getId());
        return toResponse(saved);
    }

    @Transactional
    public void softDelete(Long id, String actorEmail) {
        User user = activeUser(id);
        protectLastAdmin(user, user.getRole(), AccountStatus.LOCKED);
        user.setDeletedAt(Instant.now());
        user.setDeletedBy(actorEmail);
        user.setAccountStatus(AccountStatus.LOCKED);
        userRepo.save(user);
        refreshTokenService.revokeAllByUser(user.getId());
    }

    @Transactional
    public void restore(Long id) {
        if (userRepo.findDeletedById(id).isEmpty()) {
            throw new ResourceNotFoundException("Deleted user not found");
        }
        if (userRepo.restoreDeletedById(id) != 1) {
            throw new UserAdminException("User could not be restored");
        }
    }

    @Transactional
    public void hardDelete(Long id) {
        User user = userRepo.findById(id)
            .or(() -> userRepo.findDeletedById(id))
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        protectLastAdmin(user, user.getRole(), AccountStatus.LOCKED);
        refreshTokenService.revokeAllByUser(user.getId());
        if (userRepo.hardDeleteById(id) != 1) {
            throw new ResourceNotFoundException("User not found");
        }
    }

    private User activeUser(Long id) {
        if (id == null) {
            throw new ResourceNotFoundException("User not found");
        }
        return userRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private void protectLastAdmin(User user, UserRoleStatus nextRole, AccountStatus nextStatus) {
        boolean currentlyActiveAdmin = user.getRole() == UserRoleStatus.ADMIN
            && user.getAccountStatus() == AccountStatus.ACTIVE;
        boolean remainsActiveAdmin = nextRole == UserRoleStatus.ADMIN
            && nextStatus == AccountStatus.ACTIVE;
        if (currentlyActiveAdmin && !remainsActiveAdmin
                && userRepo.lockByRoleAndAccountStatus(
                    UserRoleStatus.ADMIN, AccountStatus.ACTIVE).size() <= 1) {
            throw new UserAdminException("The last active admin cannot be disabled, demoted, or deleted");
        }
    }

    private boolean matches(User user, AdminUserFilter filter) {
        String keyword = filter.normalizedKeyword();
        if (keyword != null
                && !contains(user.getEmail(), keyword)
                && !contains(user.getPhone(), keyword)
                && !contains(user.getFullName(), keyword)) {
            return false;
        }
        if (filter.role() != null && filter.role() != user.getRole()) return false;
        if (filter.accountStatus() != null && filter.accountStatus() != user.getAccountStatus()) return false;
        if (filter.emailVerified() != null && filter.emailVerified() != user.isEmailVerified()) return false;
        if (filter.createdFrom() != null && user.getCreatedAt().isBefore(filter.createdFrom())) return false;
        return filter.createdTo() == null || user.getCreatedAt().isBefore(filter.createdTo());
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(keyword);
    }

    private String enumName(Enum<?> value) {
        return value == null ? null : value.name();
    }

    private String normalizePhone(String phone) {
        if (isBlank(phone)) return null;
        String normalized = phone.replaceAll("[\\s\\-]", "");
        return PHONE_PATTERN.matcher(normalized).matches() ? normalized : null;
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) return null;
        String normalized = name.trim();
        if (normalized.length() > 100) {
            throw new UserAdminException("Full name must be at most 100 characters");
        }
        return normalized;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private AdminUserResponse toResponse(User user) {
        return new AdminUserResponse(
            user.getId(), user.getEmail(), user.getPhone(), user.getFullName(),
            user.getRole(), user.getAccountStatus(), user.isEmailVerified(),
            user.getCreatedAt(), user.getUpdatedAt(), user.getCreatedBy(),
            user.getUpdatedBy(), user.getDeletedAt(), user.getDeletedBy()
        );
    }
}
