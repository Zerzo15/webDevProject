package com.example.webApplication.Controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Dto.StockAdjustRequest;
import com.example.webApplication.Dto.StockAdjustmentResponse;
import com.example.webApplication.Service.InventoryAdjustmentService;
import com.example.webApplication.Utility.PaginationUtils;

/** Staff/Admin chinh ton kho. */
@RestController
@RequestMapping("/api/admin/inventory/{variantId}")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class AdminInventoryController {

    private final InventoryAdjustmentService adjustmentService;

    public AdminInventoryController(InventoryAdjustmentService adjustmentService) {
        this.adjustmentService = adjustmentService;
    }

    @PostMapping("/adjust")
    public ResponseEntity<StockAdjustmentResponse> adjust(Authentication authentication,
            @PathVariable long variantId, @RequestBody StockAdjustRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(adjustmentService.adjust(authentication.getName(), variantId, request));
    }

    @GetMapping("/adjustments")
    public PageResponse<StockAdjustmentResponse> history(@PathVariable long variantId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return adjustmentService.history(variantId, PaginationUtils.createPageable(page, size, null));
    }
}
