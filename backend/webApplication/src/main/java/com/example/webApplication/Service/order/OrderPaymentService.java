package com.example.webApplication.Service.order;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Dto.PaymentInfoResponse;
import com.example.webApplication.Entity.Order;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Exception.InvalidOrderRequestException;
import com.example.webApplication.Exception.ResourceNotFoundException;
import com.example.webApplication.Repository.OrderRepo;
import com.example.webApplication.Service.UserService;

/** Thanh toan chuyen khoan: khach xem ma QR, nhan vien xac nhan khi tien da vao tai khoan. */
@Service
public class OrderPaymentService {

    private final OrderRepo orderRepo;
    private final UserService userService;
    private final OrderViewService orderViews;
    private final BankTransferConfig bank;

    public OrderPaymentService(OrderRepo orderRepo, UserService userService, OrderViewService orderViews,
                               BankTransferConfig bank) {
        this.orderRepo = orderRepo;
        this.userService = userService;
        this.orderViews = orderViews;
        this.bank = bank;
    }

    /** Noi dung chuyen khoan; nhan vien doi chieu theo ma don nay. */
    static String transferContent(long orderId) {
        return "WELO" + orderId;
    }

    @Transactional(readOnly = true)
    public PaymentInfoResponse info(String email, long orderId) {
        long userId = userService.getByEmail(email).getId();
        Order order = orderRepo.findByIdAndUser_Id(orderId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (!PaymentMethods.BANK_TRANSFER.equals(order.getPaymentMethod()) || !bank.enabled()) {
            throw new InvalidOrderRequestException("This order is not paid by bank transfer");
        }
        String content = transferContent(order.getId());
        return new PaymentInfoResponse(order.getId(), order.getPaymentMethod(), order.getPaymentStatus(),
            order.getPaidAt(), order.getTotalAmount(), bank.bankName(), bank.accountNo(), bank.accountName(),
            content, VietQrPayload.build(bank.bin(), bank.accountNo(), order.getTotalAmount(), content));
    }

    /** Goi lai nhieu lan van chi ghi nhan mot lan (nguoi va gio dau tien). */
    @Transactional
    public OrderResponse confirmPaid(String staffEmail, long orderId) {
        Order order = orderRepo.findById(orderId)
            .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        if (!PaymentMethods.BANK_TRANSFER.equals(order.getPaymentMethod())) {
            throw new InvalidOrderRequestException("Only bank transfer orders can be confirmed as paid");
        }
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.RETURNING) {
            throw new InvalidOrderRequestException("A cancelled order cannot be confirmed as paid");
        }
        if (!PaymentMethods.PAID.equals(order.getPaymentStatus())) {
            order.setPaymentStatus(PaymentMethods.PAID);
            order.setPaidAt(Instant.now());
            order.setPaidBy(OrderViewService.actor(staffEmail));
            orderRepo.save(order);
        }
        return orderViews.toResponse(order, true);
    }
}
