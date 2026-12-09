package com.example.webApplication.Controller;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.CategoryFilter;
import com.example.webApplication.Dto.CategoryRequest;
import com.example.webApplication.Dto.CategoryResponse;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Service.CategoryService;

import jakarta.servlet.http.HttpServletRequest;
import com.example.webApplication.Utility.CatalogAccess;
import com.example.webApplication.Utility.PaginationUtils;

/**
 * Category CRUD. Reads require an authenticated session; writes require
 * ADMIN or STAFF and permanent deletion requires ADMIN.
 */
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<CategoryResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long parentId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Boolean hasProducts,
            @RequestParam(required = false) Instant createdFrom,
            @RequestParam(required = false) Instant createdTo,
            @RequestParam(defaultValue = "false") boolean deletedOnly,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            HttpServletRequest httpRequest,
            Authentication authentication) {
        boolean privileged = CatalogAccess.canSeeHidden(authentication);
        List<String> sort = sortParameters(httpRequest);
        Pageable pageable = PaginationUtils.createPageable(page, size, sort);
        CategoryFilter filter = new CategoryFilter(
            keyword, parentId, privileged ? active : Boolean.TRUE, hasProducts, createdFrom, createdTo,
            privileged && deletedOnly);
        return ResponseEntity.ok(categoryService.list(filter, pageable));
    }

    /**
     * Reads the raw {@code sort=field,dir} values. Binding them as a
     * {@code List<String>} would split each value on its comma.
     */
    private static List<String> sortParameters(HttpServletRequest request) {
        String[] values = request.getParameterValues("sort");
        return values == null ? null : List.of(values);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CategoryResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(categoryService.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<CategoryResponse> create(
            @RequestBody(required = false) CategoryRequest request,
            Authentication authentication) {
        CategoryResponse created = categoryService.create(request, actor(authentication));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<CategoryResponse> update(
            @PathVariable Long id,
            @RequestBody(required = false) CategoryRequest request) {
        return ResponseEntity.ok(categoryService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<Void> softDelete(
            @PathVariable Long id,
            Authentication authentication) {
        categoryService.softDelete(id, actor(authentication));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<Void> restore(@PathVariable Long id) {
        categoryService.restore(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/permanent")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> purge(@PathVariable Long id) {
        categoryService.purge(id);
        return ResponseEntity.noContent().build();
    }

    private String actor(Authentication authentication) {
        return authentication == null || authentication.getName() == null
            ? "system"
            : authentication.getName();
    }
}
