package com.example.webApplication.Controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
import com.example.webApplication.Dto.VoucherFilter;
import com.example.webApplication.Dto.VoucherRequest;
import com.example.webApplication.Dto.VoucherResponse;
import com.example.webApplication.Entity.VoucherType;
import com.example.webApplication.Service.VoucherService;
import com.example.webApplication.Utility.PaginationUtils;

/** Chi nhan va tra HTTP; moi quy tac nam o VoucherService. */
@RestController
@RequestMapping("/api/admin/vouchers")
@PreAuthorize("hasRole('ADMIN')")
public class AdminVoucherController {

    private final VoucherService voucherService;

    public AdminVoucherController(VoucherService voucherService) {
        this.voucherService = voucherService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<VoucherResponse>> list(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) VoucherType type,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Instant validFrom,
            @RequestParam(required = false) Instant validTo,
            @RequestParam(required = false) BigDecimal minOrderFrom,
            @RequestParam(required = false) BigDecimal minOrderTo,
            @RequestParam(defaultValue = "false") boolean deletedOnly,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            HttpServletRequest request) {
        // Doc truc tiep tu request: @RequestParam List<String> se tach "code,asc" thanh 2 gia tri
        String[] sortValues = request.getParameterValues("sort");
        List<String> sort = sortValues == null ? null : List.of(sortValues);
        Pageable pageable = PaginationUtils.createPageable(page, size, sort);
        VoucherService.requireSortable(pageable.getSort());
        if (pageable.getSort().isUnsorted()) {
            pageable = PageRequest.of(
                pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "createdAt"));
        }

        VoucherFilter filter = new VoucherFilter(
            code, type, active, validFrom, validTo, minOrderFrom, minOrderTo, deletedOnly);
        return ResponseEntity.ok(voucherService.list(filter, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<VoucherResponse> get(@PathVariable long id) {
        return ResponseEntity.ok(voucherService.get(id));
    }

    @PostMapping
    public ResponseEntity<VoucherResponse> create(@RequestBody VoucherRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(voucherService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<VoucherResponse> update(@PathVariable long id, @RequestBody VoucherRequest request) {
        return ResponseEntity.ok(voucherService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> softDelete(@PathVariable long id, Authentication authentication) {
        voucherService.softDelete(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<Void> restore(@PathVariable long id) {
        voucherService.restore(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/permanent")
    public ResponseEntity<Void> hardDelete(@PathVariable long id) {
        voucherService.hardDelete(id);
        return ResponseEntity.noContent().build();
    }
}
