package com.example.webApplication.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Dto.VoucherFilter;
import com.example.webApplication.Dto.VoucherRequest;
import com.example.webApplication.Dto.VoucherResponse;
import com.example.webApplication.Entity.Voucher;
import com.example.webApplication.Entity.VoucherType;
import com.example.webApplication.Exception.InvalidPageRequestException;
import com.example.webApplication.Exception.InvalidVoucherException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Exception.VoucherConflictException;
import com.example.webApplication.Repository.VoucherRepo;
import com.example.webApplication.Specification.SpecificationBuilder;

/**
 * Quan ly voucher cho Admin: CRUD, loc, xoa mem, khoi phuc, xoa han.
 * Voucher da co nguoi nhan thi khong sua; xoa mem roi tao cai moi.
 */
@Service
public class VoucherService {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z0-9]{1,30}$");
    private static final String DELETED_MARK = "__deleted_";
    /** Lon nhat ma cot decimal(12,2) chua duoc. */
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");
    /** Voucher chi co hieu luc toi da bay nhieu thang ke tu luc tao. */
    private static final int MAX_VALID_MONTHS = 2;
    /** Cho phep ngay bat dau lech chut it so voi luc tao, de form mo san "bay gio" khong bi tu choi. */
    private static final Duration START_GRACE = Duration.ofMinutes(5);
    private static final Set<String> SORT_FIELDS = Set.of(
        "code", "type", "discountValue", "minOrderAmount",
        "startDate", "endDate", "usedCount", "createdAt");

    private final VoucherRepo voucherRepo;

    public VoucherService(VoucherRepo voucherRepo) {
        this.voucherRepo = voucherRepo;
    }

    /** Cac truong duoc sap xep, de controller kiem tra truoc khi truy van. */
    public static void requireSortable(Sort sort) {
        for (Sort.Order order : sort) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new InvalidPageRequestException("invalid sort field: " + order.getProperty());
            }
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<VoucherResponse> list(VoucherFilter filter, Pageable pageable) {
        VoucherFilter safe = filter == null
            ? new VoucherFilter(null, null, null, null, null, null, null, false)
            : filter;

        Page<Voucher> page = safe.deletedOnly()
            ? listDeleted(safe, pageable)
            : voucherRepo.findAll(activeSpecification(safe), pageable);
        return PageResponse.from(page.map(VoucherResponse::from));
    }

    @Transactional(readOnly = true)
    public VoucherResponse get(long id) {
        return VoucherResponse.from(activeVoucher(id));
    }

    @Transactional
    public VoucherResponse create(VoucherRequest request) {
        Voucher voucher = new Voucher();
        apply(voucher, request);
        if (voucherRepo.existsByCode(voucher.getCode())) {
            throw new VoucherConflictException("Voucher code already exists");
        }
        return VoucherResponse.from(saveOrConflict(voucher));
    }

    @Transactional
    public VoucherResponse update(long id, VoucherRequest request) {
        Voucher voucher = voucherRepo.findForUpdateById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Voucher not found"));
        if (voucher.getClaimedCount() > 0 || voucher.getUsedCount() > 0) {
            throw new VoucherConflictException(
                "Voucher has been claimed; delete it and create a new one");
        }
        // Kiem tra trung ma TRUOC khi doi entity: truy van sau khi doi se tu flush va nem loi UNIQUE
        if (request != null && request.code() != null
                && voucherRepo.existsByCodeAndIdNot(request.code(), id)) {
            throw new VoucherConflictException("Voucher code already exists");
        }
        apply(voucher, request);
        return VoucherResponse.from(saveOrConflict(voucher));
    }

    /** Doi ma thanh <ma>__deleted_<id> de ma cu dung lai duoc (cot code la UNIQUE ca ban da xoa). */
    @Transactional
    public void softDelete(long id, String actor) {
        Voucher voucher = activeVoucher(id);
        voucher.setCode(voucher.getCode() + DELETED_MARK + id);
        voucher.softDelete(actor);
        voucherRepo.save(voucher);
    }

    @Transactional
    public void restore(long id) {
        Voucher voucher = voucherRepo.findDeletedById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Deleted voucher not found"));
        String originalCode = originalCode(voucher.getCode());
        if (voucherRepo.existsByCode(originalCode)) {
            throw new VoucherConflictException("Voucher code " + originalCode + " is already in use");
        }
        if (voucherRepo.restoreDeletedById(id, originalCode) != 1) {
            throw new ResourceNotFoundException("Deleted voucher not found");
        }
    }

    @Transactional
    public void hardDelete(long id) {
        voucherRepo.findDeletedById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Deleted voucher not found"));
        try {
            voucherRepo.hardDeleteDeletedById(id);
        } catch (DataIntegrityViolationException ex) {
            throw new VoucherConflictException("Voucher is referenced by orders and cannot be deleted");
        }
    }

    private Page<Voucher> listDeleted(VoucherFilter filter, Pageable pageable) {
        String type = filter.type() == null ? null : filter.type().name();
        long total = voucherRepo.countDeleted(
            filter.normalizedCode(), type, filter.active(), filter.validFrom(), filter.validTo(),
            filter.minOrderFrom(), filter.minOrderTo());
        // Thung rac luon xep theo thoi diem xoa moi nhat
        List<Voucher> content = voucherRepo.findDeleted(
            filter.normalizedCode(), type, filter.active(), filter.validFrom(), filter.validTo(),
            filter.minOrderFrom(), filter.minOrderTo(), pageable.getPageSize(), pageable.getOffset());
        return new PageImpl<>(content, pageable, total);
    }

    private Specification<Voucher> activeSpecification(VoucherFilter filter) {
        Specification<Voucher> specification = new SpecificationBuilder<Voucher>()
            .containsIgnoreCase("code", filter.code())
            .equal("type", filter.type())
            .equal("isActive", filter.active())
            .greaterThanOrEqualTo("endDate", filter.validFrom())
            .lessThanOrEqualTo("startDate", filter.validTo())
            .greaterThanOrEqualTo("minOrderAmount", filter.minOrderFrom())
            .lessThanOrEqualTo("minOrderAmount", filter.minOrderTo())
            .build();
        return specification == null ? Specification.unrestricted() : specification;
    }

    private Voucher activeVoucher(long id) {
        return voucherRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Voucher not found"));
    }

    private Voucher saveOrConflict(Voucher voucher) {
        try {
            return voucherRepo.saveAndFlush(voucher);
        } catch (DataIntegrityViolationException ex) {
            // Hai Admin cung tao mot ma: kiem tra truoc lot, rang buoc UNIQUE bat lai
            throw new VoucherConflictException("Voucher code already exists");
        }
    }

    private static String originalCode(String storedCode) {
        int mark = storedCode.lastIndexOf(DELETED_MARK);
        return mark < 0 ? storedCode : storedCode.substring(0, mark);
    }

    /** Kiem tra va ap du lieu vao voucher. Khong dong den claimed_count va used_count. */
    private static void apply(Voucher voucher, VoucherRequest request) {
        if (request == null) {
            throw new InvalidVoucherException("Voucher request is required");
        }

        String code = request.code();
        if (code == null || !CODE_PATTERN.matcher(code).matches()) {
            throw new InvalidVoucherException(
                "Code must be 1-30 characters: uppercase letters and digits only");
        }
        VoucherType type = request.type();
        if (type == null) {
            throw new InvalidVoucherException("Type is required");
        }

        BigDecimal value = request.discountValue();
        BigDecimal maxDiscount = request.maxDiscountAmount();
        if (type == VoucherType.FREESHIP) {
            // Mien toan bo phi ship nen khong can nhap gia tri; luon luu 0
            if (value != null && value.signum() < 0) {
                throw new InvalidVoucherException("Discount value must not be negative");
            }
            value = BigDecimal.ZERO;
        } else if (value == null || value.signum() <= 0) {
            throw new InvalidVoucherException("Discount value must be greater than zero");
        }
        if (type == VoucherType.PERCENT) {
            if (value.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new InvalidVoucherException("Percent must be at most 100");
            }
            if (maxDiscount != null && maxDiscount.signum() <= 0) {
                throw new InvalidVoucherException("Max discount must be greater than zero");
            }
        } else if (maxDiscount != null) {
            throw new InvalidVoucherException("Max discount only applies to PERCENT vouchers");
        }

        BigDecimal minOrder = request.minOrderAmount() == null ? BigDecimal.ZERO : request.minOrderAmount();
        if (minOrder.signum() < 0) {
            throw new InvalidVoucherException("Minimum order amount must not be negative");
        }

        requireStorable(value, "Discount value");
        requireStorable(maxDiscount, "Max discount");
        requireStorable(minOrder, "Minimum order amount");

        if (request.startDate() == null || request.endDate() == null
                || !request.endDate().isAfter(request.startDate())) {
            throw new InvalidVoucherException("End date must be after start date");
        }
        // Moc la luc tao voucher (entity moi mang gio hien tai; khi sua thi la gio tao ban dau)
        Instant createdAt = voucher.getCreatedAt();
        if (request.startDate().isBefore(createdAt.minus(START_GRACE))) {
            throw new InvalidVoucherException("Start date must not be before the voucher creation time");
        }
        Instant latestEnd = createdAt.atZone(ZoneOffset.UTC).plusMonths(MAX_VALID_MONTHS).toInstant();
        if (request.endDate().isAfter(latestEnd)) {
            throw new InvalidVoucherException(
                "Voucher can be valid for at most " + MAX_VALID_MONTHS + " months from its creation");
        }

        // Bo trong thi giu gia tri dang co (voucher moi: mac dinh cua entity)
        int usageLimit = request.usageLimit() == null ? voucher.getUsageLimit() : request.usageLimit();
        if (usageLimit < 1) {
            throw new InvalidVoucherException("Usage limit must be at least 1");
        }

        voucher.setCode(code);
        voucher.setType(type);
        voucher.setDiscountValue(value);
        voucher.setMaxDiscountAmount(maxDiscount);
        voucher.setMinOrderAmount(minOrder);
        voucher.setStartDate(request.startDate());
        voucher.setEndDate(request.endDate());
        voucher.setUsageLimit(usageLimit);
        if (request.active() != null) {
            voucher.setActive(request.active());
        }
    }

    private static void requireStorable(BigDecimal amount, String name) {
        if (amount != null && amount.compareTo(MAX_AMOUNT) > 0) {
            throw new InvalidVoucherException(name + " is too large");
        }
    }
}
