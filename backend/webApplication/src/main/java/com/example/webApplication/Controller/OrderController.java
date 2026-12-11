package com.example.webApplication.Controller;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.CancelOrderRequest;
import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Dto.OrderSummaryResponse;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Dto.PaymentInfoResponse;
import com.example.webApplication.Dto.PlaceOrderRequest;
import com.example.webApplication.Dto.SepayCheckoutResponse;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Service.order.CancelReason;
import com.example.webApplication.Service.order.OrderCancellationService;
import com.example.webApplication.Service.order.OrderPlacementService;
import com.example.webApplication.Service.order.OrderPaymentService;
import com.example.webApplication.Service.order.SepayCheckoutService;
import com.example.webApplication.Service.order.OrderProgressService;
import com.example.webApplication.Service.order.OrderViewService;
import com.example.webApplication.Utility.PaginationUtils;

import jakarta.servlet.http.HttpServletRequest;

/** Don hang cua khach: dat, xem, huy. */
@RestController
@RequestMapping("/api/orders")
@PreAuthorize("hasRole('CUSTOMER')")
public class OrderController {

    private final OrderPlacementService placementService;
    private final OrderViewService viewService;
    private final OrderCancellationService cancellationService;
    private final OrderProgressService progressService;
    private final OrderPaymentService paymentService;
    private final SepayCheckoutService sepayCheckoutService;

    public OrderController(OrderPlacementService placementService, OrderViewService viewService,
                           OrderCancellationService cancellationService, OrderProgressService progressService,
                           OrderPaymentService paymentService, SepayCheckoutService sepayCheckoutService) {
        this.placementService = placementService;
        this.viewService = viewService;
        this.cancellationService = cancellationService;
        this.progressService = progressService;
        this.paymentService = paymentService;
        this.sepayCheckoutService = sepayCheckoutService;
    }

    /** 201 khi tao don moi; 200 khi gui lai cung Idempotency-Key. */
    @PostMapping
    public ResponseEntity<OrderResponse> place(Authentication authentication,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody PlaceOrderRequest request) {
        OrderPlacementService.Placed placed =
            placementService.place(authentication.getName(), idempotencyKey, request);
        return ResponseEntity.status(placed.created() ? HttpStatus.CREATED : HttpStatus.OK).body(placed.order());
    }

    @GetMapping
    public PageResponse<OrderSummaryResponse> list(Authentication authentication,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            HttpServletRequest request) {
        // Doc truc tiep tu request: @RequestParam List<String> se tach "createdAt,asc" thanh 2 gia tri
        String[] sortValues = request.getParameterValues("sort");
        Pageable pageable = PaginationUtils.createPageable(
            page, size, sortValues == null ? null : List.of(sortValues));
        if (pageable.getSort().isUnsorted()) {
            pageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        }
        return viewService.myOrders(authentication.getName(), status, pageable);
    }

    /** Staff/Admin cung goi duoc: tra danh sach ly do cua vai tro dang goi. */
    @GetMapping("/cancel-reasons")
    @PreAuthorize("isAuthenticated()")
    public List<String> cancelReasons(Authentication authentication) {
        boolean customer = authentication.getAuthorities().stream()
            .anyMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority()));
        return CancelReason.codes(!customer);
    }

    @GetMapping("/{id}")
    public OrderResponse get(Authentication authentication, @PathVariable long id) {
        return viewService.myOrder(authentication.getName(), id);
    }

    /** Ma QR va thong tin chuyen khoan; khach goi lai de biet da duoc xac nhan chua. */
    @GetMapping("/{id}/payment")
    public PaymentInfoResponse payment(Authentication authentication, @PathVariable long id) {
        return paymentService.info(authentication.getName(), id);
    }

    /** Form da ky de chuyen khach sang trang thanh toan SePay. */
    @PostMapping("/{id}/sepay-checkout")
    public SepayCheckoutResponse sepayCheckout(Authentication authentication, @PathVariable long id) {
        return sepayCheckoutService.checkout(authentication.getName(), id);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(Authentication authentication, @PathVariable long id,
                                @RequestBody(required = false) CancelOrderRequest request) {
        return cancellationService.cancelByCustomer(authentication.getName(), id, request);
    }

    /** "Da nhan hang". */
    @PostMapping("/{id}/confirm-received")
    public OrderResponse confirmReceived(Authentication authentication, @PathVariable long id) {
        return progressService.confirmReceived(authentication.getName(), id);
    }
}
