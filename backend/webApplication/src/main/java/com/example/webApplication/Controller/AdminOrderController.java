package com.example.webApplication.Controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Dto.TransitionRequest;
import com.example.webApplication.Entity.OrderStatus;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Service.order.OrderCancellationService;
import com.example.webApplication.Service.order.OrderProgressService;

/** Xu ly don cho Staff/Admin. */
@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class AdminOrderController {

    private final OrderProgressService progressService;
    private final OrderCancellationService cancellationService;

    public AdminOrderController(OrderProgressService progressService,
                                OrderCancellationService cancellationService) {
        this.progressService = progressService;
        this.cancellationService = cancellationService;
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
