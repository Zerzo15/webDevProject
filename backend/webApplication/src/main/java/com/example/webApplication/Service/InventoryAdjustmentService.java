package com.example.webApplication.Service;

import java.math.BigDecimal;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Dto.StockAdjustRequest;
import com.example.webApplication.Dto.StockAdjustmentResponse;
import com.example.webApplication.Entity.InventoryAdjustment;
import com.example.webApplication.Exception.InvalidInventoryRequestException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.InventoryAdjustmentRepo;
import com.example.webApplication.Repository.ProductVariantRepo;

/** Chinh ton bang tay va xem lich su. Viec doi con so van do InventoryService lam. */
@Service
public class InventoryAdjustmentService {

    private static final int MAX_DELTA = 100_000;

    private final InventoryService inventoryService;
    private final InventoryAdjustmentRepo adjustmentRepo;
    private final ProductVariantRepo variantRepo;

    public InventoryAdjustmentService(InventoryService inventoryService,
            InventoryAdjustmentRepo adjustmentRepo, ProductVariantRepo variantRepo) {
        this.inventoryService = inventoryService;
        this.adjustmentRepo = adjustmentRepo;
        this.variantRepo = variantRepo;
    }

    /** Doi kho va ghi lich su chung mot giao dich: loi o dau thi ca hai cung huy. */
    @Transactional
    public StockAdjustmentResponse adjust(String email, long variantId, StockAdjustRequest request) {
        BigDecimal raw = request.delta();
        if (raw == null || raw.signum() == 0 || raw.abs().compareTo(BigDecimal.valueOf(MAX_DELTA)) > 0
                || raw.stripTrailingZeros().scale() > 0) {
            throw new InvalidInventoryRequestException(
                "delta must be a non-zero whole number between -" + MAX_DELTA + " and " + MAX_DELTA);
        }
        int delta = raw.intValueExact();
        String reason = request.reason() == null ? "" : request.reason().strip();
        if (reason.isEmpty() || reason.length() > 255) {
            throw new InvalidInventoryRequestException("reason is required, at most 255 characters");
        }

        int quantityAfter = inventoryService.adjust(variantId, delta);
        // Cot created_by dai 100, email dai toi 150
        String actor = email.length() <= 100 ? email : email.substring(0, 100);
        return StockAdjustmentResponse.from(adjustmentRepo.save(
            new InventoryAdjustment(variantId, delta, quantityAfter, reason, actor)));
    }

    @Transactional(readOnly = true)
    public PageResponse<StockAdjustmentResponse> history(long variantId, Pageable pageable) {
        if (!variantRepo.existsById(variantId)) {
            throw new ResourceNotFoundException("Product variant " + variantId + " not found");
        }
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
            Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return PageResponse.from(adjustmentRepo.findByProductVariantId(variantId, newestFirst)
            .map(StockAdjustmentResponse::from));
    }
}
