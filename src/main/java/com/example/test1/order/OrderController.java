package com.example.test1.order;

import org.springframework.http.HttpStatus;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/pharmacy/orders")
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @GetMapping
    public List<OrderDTO.OrderResponse> recentOrders(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return service.recentOrders(authentication.getName());
    }

    @PostMapping
    public OrderDTO.CheckoutResponse checkout(
            Authentication authentication,
            @RequestBody OrderDTO.CheckoutRequest request) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return service.checkout(authentication.getName(), request);
    }
}
