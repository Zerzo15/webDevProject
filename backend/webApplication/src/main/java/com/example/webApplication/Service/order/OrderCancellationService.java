package com.example.webApplication.Service.order;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Exception.InvalidCheckoutException;
import com.example.webApplication.Exception.InvalidOrderTransitionException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.OrderItemRepo;
import com.example.webApplication.Repository.OrderRepo;
import com.example.webApplication.Service.InventoryService;
import com.example.webApplication.Service.UserService;

/**
 * Huy don va nhan hang hoan. Kho chi cong lai khi don that su CANCELLED, tuc la hang dang o shop.
 * Khach tu huy thi mat voucher: khong dong den phieu va used_count.
 */
@Service
public class OrderCancellationService {

    private final UserService userService;
    private final OrderRepo orderRepo;
    private final OrderItemRepo itemRepo;
    private final OrderStateMachine stateMachine;
    private final InventoryService inventoryService;
    private final OrderViewService orderViews;

    public OrderCancellationService(UserService userService, OrderRepo orderRepo, OrderItemRepo itemRepo,
            OrderStateMachine stateMachine, InventoryService inventoryService, OrderViewService orderViews) {
        this.userService = userService;
        this.orderRepo = orderRepo;
        this.itemRepo = itemRepo;
        this.stateMachine = stateMachine;
        this.inventoryService = inventoryService;
        this.orderViews = orderViews;
    }

    /** Chua giao thi huy ngay; dang giao thi chuyen sang dang hoan hang. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse cancelByCustomer(String email, long orderId, String reason) {
        if (reason != null && reason.length() > 255) {
            throw new InvalidCheckoutException("reason must be at most 255 characters");
        }
        long userId = userService.getByEmail(email).getId();
        // Kiem tra chu don truoc khi khoa, de khong khoa duoc don cua nguoi khac.
        // Dung exists: neu nap don o day thi lock() tra lai ban cu trong bo nho, trang thai bi loi thoi
        if (!orderRepo.existsByIdAndUser_Id(orderId, userId)) {
            throw new ResourceNotFoundException("Order not found");
        }
        Order order = lock(orderId);

        OrderStatus target = order.getStatus() == OrderStatus.SHIPPING ? OrderStatus.RETURNING : OrderStatus.CANCELLED;
        if (order.getStatus() == OrderStatus.RETURNING) {
            throw new InvalidOrderTransitionException(order.getStatus(), target);
        }
        stateMachine.transition(order, target, UserRoleStatus.CUSTOMER, OrderViewService.actor(email), reason);
        if (target == OrderStatus.CANCELLED) {
            restock(orderId);
        }
        orderRepo.flush();
        return orderViews.toResponse(order);
    }

    /** Staff/Admin xac nhan hang hoan da ve toi shop. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse receiveReturn(String email, UserRoleStatus role, long orderId) {
        Order order = lock(orderId);
        // May trang thai cho Staff huy ca don chua giao, nen phai chan rieng o day
        if (order.getStatus() != OrderStatus.RETURNING) {
            throw new InvalidOrderTransitionException(order.getStatus(), OrderStatus.CANCELLED);
        }
        stateMachine.transition(order, OrderStatus.CANCELLED, role, OrderViewService.actor(email), "Returned goods received");
        restock(orderId);
        orderRepo.flush();
        return orderViews.toResponse(order);
    }

    private Order lock(long orderId) {
        return orderRepo.lockById(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    /** findLines xep theo variantId: cung thu tu khoa voi luc dat hang. */
    private void restock(long orderId) {
        itemRepo.findLines(orderId)
            .forEach(line -> inventoryService.restore(line.getVariantId(), line.getQuantity()));
    }
}
