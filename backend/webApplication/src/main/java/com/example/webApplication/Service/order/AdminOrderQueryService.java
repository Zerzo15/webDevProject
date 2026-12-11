package com.example.webApplication.Service.order;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.AdminOrderFilter;
import com.example.webApplication.Dto.AdminOrderResponse;
import com.example.webApplication.Dto.AdminOrderSummaryResponse;
import com.example.webApplication.Dto.PageResponse;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Exception.InvalidOrderRequestException;
import com.example.webApplication.Exception.InvalidPageRequestException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.OrderItemRepo;
import com.example.webApplication.Repository.OrderRepo;
import com.example.webApplication.Specification.SpecificationBuilder;

/** Staff/Admin xem don cua moi khach. */
@Service
public class AdminOrderQueryService {

    private static final Set<String> SORT_FIELDS = Set.of("id", "createdAt", "totalAmount", "status");

    private final OrderRepo orderRepo;
    private final OrderItemRepo itemRepo;
    private final OrderViewService orderViews;

    public AdminOrderQueryService(OrderRepo orderRepo, OrderItemRepo itemRepo, OrderViewService orderViews) {
        this.orderRepo = orderRepo;
        this.itemRepo = itemRepo;
        this.orderViews = orderViews;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminOrderSummaryResponse> list(AdminOrderFilter filter, Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORT_FIELDS.contains(order.getProperty())) {
                throw new InvalidPageRequestException("invalid sort field: " + order.getProperty());
            }
        }
        Page<Order> page = orderRepo.findAll(specification(filter), pageable);
        List<Long> ids = page.getContent().stream().map(Order::getId).toList();

        // Hai truy van cho ca trang, khong truy van theo tung don
        Map<Long, String> emails = ids.isEmpty() ? Map.of() : orderRepo.findOwners(ids).stream()
            .collect(Collectors.toMap(OrderRepo.OrderOwner::getOrderId, OrderRepo.OrderOwner::getEmail));
        Map<Long, Long> counts = ids.isEmpty() ? Map.of() : itemRepo.countItems(ids).stream()
            .collect(Collectors.toMap(OrderItemRepo.ItemCount::getOrderId, OrderItemRepo.ItemCount::getQuantity));

        return PageResponse.from(page.map(order -> new AdminOrderSummaryResponse(
            order.getId(), order.getStatus(), order.getCreatedAt(), emails.get(order.getId()),
            order.getRecipientName(), order.getTotalAmount(), order.getPaymentMethod(), order.getPaymentStatus(),
            counts.getOrDefault(order.getId(), 0L))));
    }

    @Transactional(readOnly = true)
    public AdminOrderResponse get(long orderId) {
        Order order = orderRepo.findById(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        // Truy van chu don la SQL thuan nen khong tu bao loi neu thieu hang: bao 404 thay vi IndexOutOfBounds
        String email = orderRepo.findOwners(List.of(orderId)).stream()
            .findFirst()
            .map(OrderRepo.OrderOwner::getEmail)
            .orElseThrow(() -> new ResourceNotFoundException("Order owner not found"));
        return new AdminOrderResponse(email, orderViews.toResponse(order, true));
    }

    private Specification<Order> specification(AdminOrderFilter filter) {
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new InvalidOrderRequestException("from must not be after to");
        }
        if (filter.minTotal() != null && filter.maxTotal() != null
                && filter.minTotal().compareTo(filter.maxTotal()) > 0) {
            throw new InvalidOrderRequestException("minTotal must not be greater than maxTotal");
        }
        String paymentMethod = filter.paymentMethod() == null || filter.paymentMethod().isBlank()
            ? null : filter.paymentMethod().trim();

        Specification<Order> result = new SpecificationBuilder<Order>()
            .equal("status", filter.status())
            .equal("paymentMethod", paymentMethod)
            .greaterThanOrEqualTo("createdAt", filter.from())
            .lessThanOrEqualTo("createdAt", filter.to())
            .greaterThanOrEqualTo("totalAmount", filter.minTotal())
            .lessThanOrEqualTo("totalAmount", filter.maxTotal())
            .build();
        if (result == null) {
            result = Specification.unrestricted();
        }
        return filter.keyword() == null || filter.keyword().isBlank()
            ? result : result.and(keyword(filter.keyword().trim()));
    }

    /** Tu khoa la mot phan email; neu toan chu so thi con khop ma don. */
    private Specification<Order> keyword(String keyword) {
        List<Long> userIds = orderRepo.findUserIdsByEmail(keyword);
        Long orderId = keyword.matches("[0-9]{1,18}") ? Long.valueOf(keyword) : null;
        return (root, query, builder) -> {
            var byEmail = userIds.isEmpty() ? builder.disjunction() : root.get("user").get("id").in(userIds);
            return orderId == null ? byEmail : builder.or(byEmail, builder.equal(root.get("id"), orderId));
        };
    }
}
