package com.example.test1.order.warehouse;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/warehouse/orders")
@PreAuthorize("hasRole('WAREHOUSE')")
public class WarehouseOrdersController {
    private final WarehouseOrdersService service;

    public WarehouseOrdersController(WarehouseOrdersService service) {
        this.service = service;
    }

    private String accountEmail(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return authentication.getName();
    }

    @GetMapping
    public List<WarehouseOrdersDTO.OrderSummary> list(Authentication authentication) {
        return service.recentOrders(accountEmail(authentication));
    }

    @GetMapping("/{orderId}")
    public WarehouseOrdersDTO.OrderDetails details(
            Authentication authentication, @PathVariable UUID orderId) {
        return service.details(accountEmail(authentication), orderId);
    }

    @PatchMapping("/{orderId}/status")
    public WarehouseOrdersDTO.OrderDetails changeStatus(
            Authentication authentication, @PathVariable UUID orderId,
            @RequestBody WarehouseOrdersDTO.ChangeStatusRequest request) {
        return service.changeStatus(accountEmail(authentication), orderId, request);
    }
}
