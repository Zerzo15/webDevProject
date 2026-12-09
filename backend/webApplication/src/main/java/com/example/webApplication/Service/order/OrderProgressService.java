package com.example.webApplication.Service.order;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Dto.TransitionRequest;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Exception.InvalidOrderRequestException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.OrderRepo;
import com.example.webApplication.Service.UserService;

/** Dua don di tiep: shop xac nhan, giao hang; khach bam "Da nhan". Khong dong den kho va voucher. */
@Service
public class OrderProgressService {

    /** Huy va hoan hang co kem tra kho, voucher nen khong di qua day. */
    private static final Set<OrderStatus> SHOP_STEPS =
        Set.of(OrderStatus.AWAITING_PICKUP, OrderStatus.SHIPPING, OrderStatus.DELIVERED);

    private final UserService userService;
    private final OrderRepo orderRepo;
    private final OrderStateMachine stateMachine;
    private final OrderViewService orderViews;

    public OrderProgressService(UserService userService, OrderRepo orderRepo,
            OrderStateMachine stateMachine, OrderViewService orderViews) {
        this.userService = userService;
        this.orderRepo = orderRepo;
        this.stateMachine = stateMachine;
        this.orderViews = orderViews;
    }

    /** Staff/Admin chuyen don sang buoc tiep theo. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse advance(String email, UserRoleStatus role, long orderId, TransitionRequest request) {
        OrderStatus to = request == null ? null : request.to();
        if (to == null || !SHOP_STEPS.contains(to)) {
            throw new InvalidOrderRequestException(
                "to must be AWAITING_PICKUP, SHIPPING, DELIVERED, CANCELLED or RETURNING");
        }
        String trackingCode = to == OrderStatus.SHIPPING ? requireTrackingCode(request.trackingCode()) : null;

        Order order = lock(orderId);
        stateMachine.transition(order, to, role, OrderViewService.actor(email), null);
        if (trackingCode != null) {
            order.setTrackingCode(trackingCode);
        }
        orderRepo.flush();
        return orderViews.toResponse(order);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse confirmReceived(String email, long orderId) {
        long userId = userService.getByEmail(email).getId();
        // Dung exists roi moi khoa: xem giai thich o OrderCancellationService
        if (!orderRepo.existsByIdAndUser_Id(orderId, userId)) {
            throw new ResourceNotFoundException("Order not found");
        }
        Order order = lock(orderId);
        stateMachine.transition(order, OrderStatus.COMPLETED, UserRoleStatus.CUSTOMER,
            OrderViewService.actor(email), null);
        orderRepo.flush();
        return orderViews.toResponse(order);
    }

    /** Khoa dong don: hai thao tac cung luc tren mot don phai chay lan luot. */
    private Order lock(long orderId) {
        return orderRepo.lockById(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private static String requireTrackingCode(String trackingCode) {
        if (trackingCode == null || trackingCode.isBlank() || trackingCode.trim().length() > 100) {
            throw new InvalidOrderRequestException("trackingCode is required and must be at most 100 characters");
        }
        return trackingCode.trim();
    }
}
