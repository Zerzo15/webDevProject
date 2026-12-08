package com.example.webApplication.Controller;

import java.time.Instant;
import java.util.Arrays;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.AdminUserCreateRequest;
import com.example.webApplication.Dto.AdminUserFilter;
import com.example.webApplication.Dto.AdminUserResponse;
import com.example.webApplication.Dto.AdminUserUpdateRequest;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Entity.AccountStatus;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Service.AdminUserService;
import com.example.webApplication.Utility.AdminUserSorting;
import com.example.webApplication.Utility.PaginationUtils;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {
    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<AdminUserResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) UserRoleStatus role,
            @RequestParam(required = false) AccountStatus accountStatus,
            @RequestParam(required = false) Boolean emailVerified,
            @RequestParam(required = false) Instant createdFrom,
            @RequestParam(required = false) Instant createdTo,
            @RequestParam(defaultValue = "false") boolean deletedOnly,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            HttpServletRequest request) {
        String[] sort = request.getParameterValues("sort");
        Pageable pageable = AdminUserSorting.validate(
            PaginationUtils.createPageable(
                page, size, sort == null ? null : Arrays.asList(sort))
        );
        AdminUserFilter filter = new AdminUserFilter(
            keyword, role, accountStatus, emailVerified,
            createdFrom, createdTo, deletedOnly
        );
        return ResponseEntity.ok(adminUserService.list(filter, pageable));
    }

    @PostMapping
    public ResponseEntity<AdminUserResponse> create(
            @RequestBody AdminUserCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(adminUserService.create(request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<AdminUserResponse> update(
            @PathVariable Long id,
            @RequestBody AdminUserUpdateRequest request) {
        return ResponseEntity.ok(adminUserService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> softDelete(
            @PathVariable Long id,
            Authentication authentication) {
        String actor = authentication == null || authentication.getName() == null
            ? "SYSTEM"
            : authentication.getName();
        adminUserService.softDelete(id, actor);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<Void> restore(@PathVariable Long id) {
        adminUserService.restore(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<Void> hardDelete(@PathVariable Long id) {
        adminUserService.hardDelete(id);
        return ResponseEntity.noContent().build();
    }
}
