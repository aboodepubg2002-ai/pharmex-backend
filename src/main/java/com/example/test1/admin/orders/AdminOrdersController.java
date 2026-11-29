package com.example.test1.admin.orders;

import com.example.test1.order.Order;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrdersController {
    private final AdminOrdersRepository repo;
    public AdminOrdersController(AdminOrdersRepository repo) { this.repo = repo; }

    public record OrderRow(UUID id, String pharmacyName, String warehouseName,
                           String status, BigDecimal totalAmount, Instant createdAt) {}
    public record ItemRow(UUID id, String nameAr, String nameEn, int quantity,
                          BigDecimal unitPrice, BigDecimal lineTotal) {}
    public record Detail(OrderRow order, List<ItemRow> items) {}
    public record PageResult(List<OrderRow> items, int page, int size,
                             long totalElements, int totalPages) {}
    public record Statistics(long total, Map<String,Long> byStatus, BigDecimal deliveredOrderValue) {}

    @GetMapping
    public PageResult list(@RequestParam(defaultValue="") String q,
                           @RequestParam(defaultValue="ALL") String status,
                           @RequestParam(defaultValue="0") int page,
                           @RequestParam(defaultValue="15") int size) {
        if (page < 0 || size < 1 || size > 50 || q.length() > 150)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid filter");
        Order.Status state = null;
        if (!"ALL".equalsIgnoreCase(status)) {
            try { state = Order.Status.valueOf(status.toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid status");
            }
        }
        var result = repo.search(state, q.isBlank()?"%":"%"+q.toLowerCase(Locale.ROOT).trim()+"%", PageRequest.of(page,size));
        return new PageResult(result.map(this::row).getContent(),page,size,
                result.getTotalElements(),result.getTotalPages());
    }
    @GetMapping("/{id}")
    public Detail details(@PathVariable UUID id) {
        var order = repo.details(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        var lines = order.getItems().stream().map(i -> new ItemRow(
                i.getId(), i.getNameArSnapshot(), i.getNameEnSnapshot(),
                i.getQuantity(), i.getUnitPrice(), i.getLineTotal())).toList();
        return new Detail(row(order), lines);
    }
    @GetMapping("/stats")
    public Statistics stats() {
        Map<String,Long> counts = new LinkedHashMap<>();
        for (Order.Status s:Order.Status.values()) counts.put(s.name(),0L);
        for (Object[] item:repo.statusCounts()) counts.put(((Order.Status)item[0]).name(), ((Number)item[1]).longValue());
        return new Statistics(counts.values().stream().mapToLong(Long::longValue).sum(),
                counts,repo.sumForStatus(Order.Status.DELIVERED));
    }
    private OrderRow row(Order o) {
        // Never confuse order value with paid revenue or commission.
        return new OrderRow(o.getId(), o.getPharmacy().getPharmacyName(),
                o.getWarehouse().getWarehouseName(),o.getStatus().name(),
                o.getTotalAmount(),o.getCreatedAt());
    }
}
