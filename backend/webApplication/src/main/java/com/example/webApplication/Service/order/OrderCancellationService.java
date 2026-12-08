package com.example.webApplication.Service.order;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Dto.CancelOrderRequest;
import com.example.webApplication.Dto.TransitionRequest;
import com.example.webApplication.Repository.OrderStatusHistoryRepo;
import com.example.webApplication.Repository.UserVoucherRepo;
import com.example.webApplication.Repository.VoucherRepo;
import com.example.webApplication.Repository.VoucherUsageRepo;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Exception.InvalidOrderTransitionException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.OrderItemRepo;
import com.example.webApplication.Repository.OrderRepo;
import com.example.webApplication.Service.InventoryService;
import com.example.webApplication.Service.UserService;

/**
 * Huy don va nhan hang hoan. Kho chi cong lai khi don that su CANCELLED, tuc la hang dang o shop.
 * Khach tu huy thi mat voucher; shop huy (ke ca giao that bai) thi tra voucher ve vi.
 * Thu tu khoa: don, voucher, bien the, cung chieu voi luc dat hang.
 */
@Service
public class OrderCancellationService {

    private final UserService userService;
    private final OrderRepo orderRepo;
    private final OrderItemRepo itemRepo;
    private final OrderStateMachine stateMachine;
    private final InventoryService inventoryService;
    private final OrderViewService orderViews;
    private final OrderStatusHistoryRepo historyRepo;
    private final VoucherUsageRepo voucherUsageRepo;
    private final VoucherRepo voucherRepo;
    private final UserVoucherRepo userVoucherRepo;

    public OrderCancellationService(UserService userService, OrderRepo orderRepo, OrderItemRepo itemRepo,
            OrderStateMachine stateMachine, InventoryService inventoryService, OrderViewService orderViews,
            OrderStatusHistoryRepo historyRepo, VoucherUsageRepo voucherUsageRepo, VoucherRepo voucherRepo,
            UserVoucherRepo userVoucherRepo) {
        this.userService = userService;
        this.orderRepo = orderRepo;
        this.itemRepo = itemRepo;
        this.stateMachine = stateMachine;
        this.inventoryService = inventoryService;
        this.orderViews = orderViews;
        this.historyRepo = historyRepo;
        this.voucherUsageRepo = voucherUsageRepo;
        this.voucherRepo = voucherRepo;
        this.userVoucherRepo = userVoucherRepo;
    }

    /** Chua giao thi huy ngay; dang giao thi chuyen sang dang hoan hang. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse cancelByCustomer(String email, long orderId, CancelOrderRequest request) {
        String reason = CancelReason.format(request == null ? null : request.reasonCode(),
            request == null ? null : request.note(), false);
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

    /**
     * Shop huy don chua giao (CANCELLED), hoac bao giao that bai (RETURNING).
     * Giao that bai thi kho va voucher chi tra khi hang ve toi shop.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrderResponse cancelByShop(String email, UserRoleStatus role, long orderId, TransitionRequest request) {
        OrderStatus target = request.to();
        String reason = CancelReason.format(request.reasonCode(), request.note(), true);
        Order order = lock(orderId);
        // RETURNING -> CANCELLED chi di qua receiveReturn, vi phai biet ai khoi xuong
        if (order.getStatus() == OrderStatus.RETURNING) {
            throw new InvalidOrderTransitionException(order.getStatus(), target);
        }
        stateMachine.transition(order, target, role, OrderViewService.actor(email), reason);
        if (target == OrderStatus.CANCELLED) {
            returnVoucher(orderId);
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
        boolean shopStartedReturn = historyRepo.findByOrderIdOrderByChangedAtAscIdAsc(orderId).stream()
            .anyMatch(step -> step.getToStatus() == OrderStatus.RETURNING
                && CancelReason.isFromShop(step.getReason()));
        stateMachine.transition(order, OrderStatus.CANCELLED, role, OrderViewService.actor(email), "Returned goods received");
        if (shopStartedReturn) {
            returnVoucher(orderId);
        }
        restock(orderId);
        orderRepo.flush();
        return orderViews.toResponse(order);
    }

    private Order lock(long orderId) {
        return orderRepo.lockById(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    /** Tra luot cho kho voucher va tra phieu ve vi. Don khong dung voucher thi khong lam gi. */
    private void returnVoucher(long orderId) {
        voucherUsageRepo.findOwnerByOrderId(orderId).ifPresent(usage -> {
            voucherUsageRepo.deleteByOrderId(orderId);
            voucherRepo.returnUse(usage.getVoucherId());
            userVoucherRepo.markUnused(usage.getUserId(), usage.getVoucherId());
        });
    }

    /** findLines xep theo variantId: cung thu tu khoa voi luc dat hang. */
    private void restock(long orderId) {
        itemRepo.findLines(orderId)
            .forEach(line -> inventoryService.restore(line.getVariantId(), line.getQuantity()));
    }
}
