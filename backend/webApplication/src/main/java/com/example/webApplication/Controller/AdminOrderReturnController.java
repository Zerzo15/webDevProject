package com.example.webApplication.Controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.OrderResponse;
import com.example.webApplication.Entity.UserRoleStatus;
import com.example.webApplication.Service.order.OrderCancellationService;

/** Nhan hang hoan. Cac API quan tri don con lai thuoc D3-6. */
@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
public class AdminOrderReturnController {

    private final OrderCancellationService cancellationService;

    public AdminOrderReturnController(OrderCancellationService cancellationService) {
        this.cancellationService = cancellationService;
    }

    @PostMapping("/{id}/receive-return")
    public OrderResponse receiveReturn(Authentication authentication, @PathVariable long id) {
        UserRoleStatus role = authentication.getAuthorities().stream()
            .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())) ? UserRoleStatus.ADMIN : UserRoleStatus.STAFF;
        return cancellationService.receiveReturn(authentication.getName(), role, id);
    }
}
