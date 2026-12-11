package com.example.webApplication.Controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.AdminOrderFilter;
import com.example.webApplication.Dto.AdminOrderResponse;
import com.example.webApplication.Dto.AdminOrderSummaryResponse;
import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Dto.TransitionRequest;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Service.order.AdminOrderQueryService;
import com.example.webApplication.Service.order.OrderCancellationService;
import com.example.webApplication.Service.order.OrderPaymentService;
import com.example.webApplication.Service.order.OrderProgressService;
import com.example.webApplication.Utility.PaginationUtils;

import jakarta.servlet.http.HttpServletRequest;

/** Xu ly don cho Staff/Admin. */
@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class AdminOrderController {

    private final OrderProgressService progressService;
    private final OrderCancellationService cancellationService;
    private final AdminOrderQueryService queryService;
    private final OrderPaymentService paymentService;

    public AdminOrderController(OrderProgressService progressService,
                                OrderCancellationService cancellationService,
                                AdminOrderQueryService queryService,
                                OrderPaymentService paymentService) {
        this.paymentService = paymentService;
        this.progressService = progressService;
        this.cancellationService = cancellationService;
        this.queryService = queryService;
    }

    /**
     * from/to dang ISO, vi du 2026-12-01T00:00:00Z.
     * paymentMethod chi nhan mot gia tri (he thong hien chi co COD); can loc nhieu phuong thuc thi doi sang danh sach.
     */
    @GetMapping
    public PageResponse<AdminOrderSummaryResponse> list(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) BigDecimal minTotal,
            @RequestParam(required = false) BigDecimal maxTotal,
            @RequestParam(required = false) String paymentMethod,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            HttpServletRequest request) {
        // Doc truc tiep tu request: @RequestParam List<String> se tach "createdAt,asc" thanh 2 gia tri
        String[] sortValues = request.getParameterValues("sort");
        Pageable pageable = PaginationUtils.createPageable(
            page, size, sortValues == null ? null : List.of(sortValues));
        Sort sort = pageable.getSort().isUnsorted()
            ? Sort.by(Sort.Direction.DESC, "createdAt") : pageable.getSort();
        // Them id vao cuoi de cac don trung gia tri khong nhay qua lai giua cac trang
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by(Sort.Direction.DESC, "id"));
        }
        return queryService.list(
            new AdminOrderFilter(status, from, to, minTotal, maxTotal, paymentMethod, keyword),
            PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort));
    }

    @GetMapping("/{id}")
    public AdminOrderResponse get(@PathVariable long id) {
        return queryService.get(id);
    }

    @PostMapping("/{id}/transitions")
    public OrderResponse transition(Authentication authentication, @PathVariable long id,
                                    @RequestBody TransitionRequest request) {
        // Huy va giao that bai co kem tra kho, voucher nen di duong rieng
        if (request.to() == OrderStatus.CANCELLED || request.to() == OrderStatus.RETURNING) {
            return cancellationService.cancelByShop(authentication.getName(), roleOf(authentication), id, request);
        }
        return progressService.advance(authentication.getName(), roleOf(authentication), id, request);
    }

    /** Nhan vien da thay tien chuyen khoan vao tai khoan. */
    @PostMapping("/{id}/confirm-payment")
    public OrderResponse confirmPayment(Authentication authentication, @PathVariable long id) {
        return paymentService.confirmPaid(authentication.getName(), id);
    }

    @PostMapping("/{id}/receive-return")
    public OrderResponse receiveReturn(Authentication authentication, @PathVariable long id) {
        return cancellationService.receiveReturn(authentication.getName(), roleOf(authentication), id);
    }

    /** Vai tro lay tu token, khong nhan tu client. */
    private static UserRoleStatus roleOf(Authentication authentication) {
        return authentication.getAuthorities().stream()
            .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())) ? UserRoleStatus.ADMIN : UserRoleStatus.STAFF;
    }
}
