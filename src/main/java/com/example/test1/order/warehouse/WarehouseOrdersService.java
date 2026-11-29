package com.example.test1.order.warehouse;

import com.example.test1.notifications.NotificationService;
import com.example.test1.order.Order;
import com.example.test1.order.OrderItem;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehousProduct.WarehouseProduct;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class WarehouseOrdersService {
    private final WarehouseOrdersRepository repository;
    private final NotificationService notificationService;

    public WarehouseOrdersService(
            WarehouseOrdersRepository repository,
            NotificationService notificationService
    ) {
        this.repository = repository;
        this.notificationService = notificationService;
    }

    private Warehouse currentWarehouse(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return repository.findWarehouseForAccount(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Warehouse account required"));
    }

    @Transactional(readOnly = true)
    public List<WarehouseOrdersDTO.OrderSummary> recentOrders(String email) {
        UUID warehouseId = currentWarehouse(email).getId();
        return repository.findRecentForWarehouse(warehouseId).stream()
                .sorted(Comparator.comparing(Order::getCreatedAt).reversed())
                .map(this::summary)
                .toList();
    }

    @Transactional(readOnly = true)
    public WarehouseOrdersDTO.OrderDetails details(String email, UUID orderId) {
        UUID warehouseId = currentWarehouse(email).getId();
        Order order = repository.findDetails(orderId, warehouseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        return detailsOf(order);
    }

    @Transactional
    public WarehouseOrdersDTO.OrderDetails changeStatus(
            String email, UUID orderId, WarehouseOrdersDTO.ChangeStatusRequest request) {
        UUID warehouseId = currentWarehouse(email).getId();
        if (request == null || request.status() == null || request.status().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target status is required");
        }
        final Order.Status target;
        try {
            target = Order.Status.valueOf(request.status().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown status");
        }

        // Lock the exact order FIRST; requests to other warehouses are not modifiable.
        Order order = repository.lockOrder(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!order.getWarehouse().getId().equals(warehouseId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
        if (!allowedNext(order.getStatus()).contains(target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid status transition; refresh the order");
        }

        if (target == Order.Status.REJECTED) {
            String reason = request.rejectionReason() == null ? "" : request.rejectionReason().trim();
            if (reason.length() < 5 || reason.length() > 500) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rejection reason must contain 5 to 500 characters");
            }
            // Checkout already reserved stock. On rejection, release it exactly once.
            // Lock rows in a stable order and restore ALL quantities transactionally.
            Map<UUID, Integer> quantities = order.getItems().stream()
                    .collect(Collectors.groupingBy(
                            item -> item.getWarehouseProduct().getId(),
                            Collectors.summingInt(OrderItem::getQuantity)));
            List<UUID> ids = quantities.keySet().stream().sorted().toList();
            for (UUID id : ids) {
                WarehouseProduct listing = repository.lockProduct(id)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.CONFLICT, "Original product listing no longer exists"));
                listing.setQuantity(Math.addExact(listing.getQuantity(), quantities.get(id)));
            }
            order.setRejectionReason(reason);
        } else {
            order.setRejectionReason(null);
        }
        order.setStatus(target);

        // Notify the pharmacy about the status change
        notificationService.orderStatusChanged(order);
        
        // Managed JPA entity is saved on commit; no separate persist call is needed.
        return detailsOf(order);
    }

    private Set<Order.Status> allowedNext(Order.Status current) {
        return switch (current) {
            case PENDING -> Set.of(Order.Status.ACCEPTED, Order.Status.REJECTED);
            case ACCEPTED -> Set.of(Order.Status.PREPARING);
            case PREPARING -> Set.of(Order.Status.SHIPPED);
            case SHIPPED -> Set.of(Order.Status.DELIVERED);
            default -> Set.of();
        };
    }

    private WarehouseOrdersDTO.OrderSummary summary(Order o) {
        return new WarehouseOrdersDTO.OrderSummary(
                o.getId(), o.getPharmacy().getPharmacyName(), o.getStatus().name(),
                o.getCreatedAt(), o.getTotalAmount(), o.getItems().size(),
                o.getItems().stream().mapToInt(OrderItem::getQuantity).sum());
    }

    private WarehouseOrdersDTO.OrderDetails detailsOf(Order o) {
        var p = o.getPharmacy();
        List<WarehouseOrdersDTO.OrderLine> lines = o.getItems().stream()
                .map(item -> new WarehouseOrdersDTO.OrderLine(
                        item.getWarehouseProduct().getId(), item.getNameArSnapshot(),
                        item.getNameEnSnapshot(), item.getQuantity(),
                        item.getUnitPrice(), item.getLineTotal()))
                .toList();
        return new WarehouseOrdersDTO.OrderDetails(
                o.getId(), p.getPharmacyName(), p.getAddress(),
                p.getGovernorate() == null ? "" : p.getGovernorate().name(),
                p.getPharmaceutical().getPhone(), o.getStatus().name(),
                o.getRejectionReason(), o.getCreatedAt(), o.getTotalAmount(), lines);
    }
}
