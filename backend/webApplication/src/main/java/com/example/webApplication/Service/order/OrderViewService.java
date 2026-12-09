package com.example.webApplication.Service.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Dto.OrderSummaryResponse;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Exception.InvalidPageRequestException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.OrderItemRepo;
import com.example.webApplication.Repository.OrderRepo;
import com.example.webApplication.Repository.OrderStatusHistoryRepo;
import com.example.webApplication.Service.UserService;

/** Doc don hang: danh sach va chi tiet. */
@Service
public class OrderViewService {

    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "totalAmount", "id");

    private final UserService userService;
    private final OrderRepo orderRepo;
    private final OrderItemRepo itemRepo;
    private final OrderStatusHistoryRepo historyRepo;

    public OrderViewService(UserService userService, OrderRepo orderRepo,
                            OrderItemRepo itemRepo, OrderStatusHistoryRepo historyRepo) {
        this.userService = userService;
        this.orderRepo = orderRepo;
        this.itemRepo = itemRepo;
        this.historyRepo = historyRepo;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> myOrders(String email, OrderStatus status, Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new InvalidPageRequestException("invalid sort field: " + order.getProperty());
            }
        }
        long userId = userService.getByEmail(email).getId();
        Page<Order> page = status == null
            ? orderRepo.findByUser_Id(userId, pageable)
            : orderRepo.findByUser_IdAndStatus(userId, status, pageable);

        Map<Long, Long> counts = page.isEmpty() ? Map.of()
            : itemRepo.countItems(page.getContent().stream().map(Order::getId).toList()).stream()
                .collect(Collectors.toMap(OrderItemRepo.ItemCount::getOrderId, OrderItemRepo.ItemCount::getQuantity));

        return PageResponse.from(page.map(order -> new OrderSummaryResponse(
            order.getId(), order.getStatus(), order.getCreatedAt(), order.getTotalAmount(),
            counts.getOrDefault(order.getId(), 0L))));
    }

    /** Don cua nguoi khac cung tra 404, khong tiet lo la no ton tai. */
    @Transactional(readOnly = true)
    public OrderResponse myOrder(String email, long orderId) {
        long userId = userService.getByEmail(email).getId();
        return toResponse(orderRepo.findByIdAndUser_Id(orderId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found")));
    }

    OrderResponse toResponse(Order order) {
        return toResponse(order, false);
    }

    OrderResponse toResponse(Order order, boolean withActors) {
        List<OrderResponse.Line> lines = itemRepo.findLines(order.getId()).stream()
            .map(row -> new OrderResponse.Line(row.getVariantId(), row.getProductName(), row.getSize(),
                row.getColor(), row.getUnitPrice(), row.getQuantity(),
                row.getUnitPrice().multiply(BigDecimal.valueOf(row.getQuantity()))))
            .toList();
        BigDecimal subtotal = lines.stream().map(OrderResponse.Line::lineTotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<OrderResponse.Step> history = historyRepo.findByOrderIdOrderByChangedAtAscIdAsc(order.getId()).stream()
            .map(h -> new OrderResponse.Step(h.getFromStatus(), h.getToStatus(), h.getChangedAt(), h.getReason(),
                withActors ? h.getChangedBy() : null))
            .toList();
        // Voucher da xoa mem co ma dang <ma>__deleted_<id>
        String voucherCode = orderRepo.findVoucherCode(order.getId())
            .map(code -> code.split("__deleted_")[0])
            .orElse(null);

        return new OrderResponse(order.getId(), order.getStatus(), order.getCreatedAt(),
            order.getRecipientName(), order.getRecipientPhone(), order.getShippingAddressText(), order.getNote(),
            order.getPaymentMethod(), order.getTrackingCode(), lines, subtotal, order.getShippingFee(),
            voucherCode, order.getDiscountAmount(), order.getShippingDiscount(), order.getTotalAmount(), history);
    }

    /** Cot changed_by dai 100, email dai toi 150. */
    static String actor(String email) {
        return email.length() <= 100 ? email : email.substring(0, 100);
    }
}
