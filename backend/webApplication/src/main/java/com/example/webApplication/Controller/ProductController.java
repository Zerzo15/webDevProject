package com.example.webApplication.Controller;

import java.math.BigDecimal;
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

import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Dto.ProductFilter;
import com.example.webApplication.Dto.ProductRequest;
import com.example.webApplication.Dto.ProductResponse;
import com.example.webApplication.Dto.FilterOptionsResponse;
import com.example.webApplication.Service.CatalogQueryService;
import com.example.webApplication.Service.ProductFilterOptionsService;
import com.example.webApplication.Service.ProductService;
import com.example.webApplication.Utility.CatalogAccess;
import com.example.webApplication.Utility.PaginationUtils;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Product endpoints. Reads are for signed-in users until the storefront opens
 * public GETs in SecurityConfiguration; writes are ADMIN/STAFF, purge is ADMIN.
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final CatalogQueryService catalogQueryService;
    private final ProductFilterOptionsService filterOptionsService;

    public ProductController(
            ProductService productService,
            CatalogQueryService catalogQueryService,
            ProductFilterOptionsService filterOptionsService) {
        this.productService = productService;
        this.catalogQueryService = catalogQueryService;
        this.filterOptionsService = filterOptionsService;
    }

    /** Size, mau va khoang gia co that cua san pham dang ban, cho bo loc o trang cua hang. */
    @GetMapping("/filter-options")
    public ResponseEntity<FilterOptionsResponse> filterOptions() {
        return ResponseEntity.ok(filterOptionsService.get());
    }

    @GetMapping
    public ResponseEntity<PageResponse<ProductResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Long tagId,
            @RequestParam(required = false) Boolean inStock,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String variantSize,
            @RequestParam(required = false) String color,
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
        ProductFilter filter = new ProductFilter(
            keyword, categoryId, minPrice, maxPrice, tagId, inStock, privileged ? active : Boolean.TRUE,
            variantSize, color, createdFrom, createdTo, privileged && deletedOnly);
        return ResponseEntity.ok(catalogQueryService.list(filter, pageable));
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
    public ResponseEntity<ProductResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(productService.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ProductResponse> create(
            @RequestBody(required = false) ProductRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(productService.create(request, actor(authentication)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<ProductResponse> update(
            @PathVariable Long id,
            @RequestBody(required = false) ProductRequest request) {
        return ResponseEntity.ok(productService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<Void> softDelete(
            @PathVariable Long id,
            Authentication authentication) {
        productService.softDelete(id, actor(authentication));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("hasAnyRole('ADMIN','STAFF')")
    public ResponseEntity<Void> restore(@PathVariable Long id) {
        productService.restore(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/permanent")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> purge(@PathVariable Long id) {
        productService.purge(id);
        return ResponseEntity.noContent().build();
    }

    private String actor(Authentication authentication) {
        return authentication == null || authentication.getName() == null
            ? "system"
            : authentication.getName();
    }
}
