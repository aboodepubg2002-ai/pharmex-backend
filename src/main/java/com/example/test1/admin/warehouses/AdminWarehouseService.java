package com.example.test1.admin.warehouses;

import com.example.test1.admin.warehouseapproval.WarehouseApprovalDTO;
import com.example.test1.admin.warehouseapproval.WarehouseApprovalService;
import com.example.test1.order.Order;
import com.example.test1.userAccount.VerificationStatus;
import com.example.test1.warehouse.Warehouse;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AdminWarehouseService {
    private final AdminWarehouseRepository warehouses;
    private final AdminWarehouseOrderRepository orders;
    private final AdminWarehouseAuditReadRepository audits;
    private final WarehouseApprovalService approvals;

    public AdminWarehouseService(AdminWarehouseRepository warehouses,
                                 AdminWarehouseOrderRepository orders,
                                 AdminWarehouseAuditReadRepository audits,
                                 WarehouseApprovalService approvals) {
        this.warehouses = warehouses;
        this.orders = orders;
        this.audits = audits;
        this.approvals = approvals;
    }

    private record Activity(long orders, Instant lastOrderAt) {}
    private record Delivered(long count, BigDecimal gmv) {}

    @Transactional(readOnly = true)
    public AdminWarehouseDTO.PageResult list(String q, String status, int page, int size) {
        if (page < 0 || size < 1 || size > 50 || (q != null && q.length() > 150)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid search or pagination");
        }
        var filter = parseStatus(status);
        var pattern = q == null || q.isBlank() ? "%" : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        var result = warehouses.search(filter, pattern, PageRequest.of(page, size));
        var ids = result.getContent().stream().map(Warehouse::getId).toList();
        var activities = loadActivity(ids);
        var delivered = loadDelivered(ids);
        var since = Instant.now().minus(30, ChronoUnit.DAYS);
        var items = result.getContent().stream()
                .map(w -> summary(w, activities.get(w.getId()), delivered.get(w.getId()), since))
                .toList();
        return new AdminWarehouseDTO.PageResult(items, page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public AdminWarehouseDTO.Stats stats() {
        Map<String, Long> counts = new HashMap<>();
        for (Object[] row : warehouses.countsByStatus()) {
            String status = row[0] == null ? "PENDING" : ((VerificationStatus) row[0]).name();
            counts.merge(status, ((Number) row[1]).longValue(), Long::sum);
        }
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return new AdminWarehouseDTO.Stats(total,
                counts.getOrDefault("PENDING", 0L),
                counts.getOrDefault("APPROVED", 0L),
                counts.getOrDefault("REJECTED", 0L),
                counts.getOrDefault("SUSPENDED", 0L),
                orders.activeLast30Days(Instant.now().minus(30, ChronoUnit.DAYS)));
    }

    @Transactional(readOnly = true)
    public AdminWarehouseDTO.Details details(UUID id) {
        Warehouse w = warehouses.findDetails(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        var ids = List.of(id);
        var summary = summary(w, loadActivity(ids).get(id), loadDelivered(ids).get(id),
                Instant.now().minus(30, ChronoUnit.DAYS));
        var history = audits.history(id).stream().map(a -> new AdminWarehouseDTO.ReviewEvent(
                (String) a[0], (String) a[1], (String) a[2],
                (String) a[3], (Instant) a[4])).toList();
        return new AdminWarehouseDTO.Details(summary,
                w.getProfessionalLicenseImageUrl(), w.getIdCardFrontImageUrl(),
                w.getIdCardBackImageUrl(), history);
    }

    // Decisions and audit remain centralized in the existing WarehouseApprovalService.
    public AdminWarehouseDTO.Details changeStatus(UUID id, String adminEmail,
                                                   AdminWarehouseDTO.ChangeStatusRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request is required");
        }
        approvals.decide(id, adminEmail,
                new WarehouseApprovalDTO.Decision(request.status(), request.reason()));
        return details(id);
    }

    private Map<UUID, Activity> loadActivity(List<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        return orders.activity(ids).stream().collect(Collectors.toMap(
                row -> (UUID) row[0],
                row -> new Activity(((Number) row[1]).longValue(), (Instant) row[2])));
    }

    private Map<UUID, Delivered> loadDelivered(List<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        return orders.deliveredTotals(ids, Order.Status.DELIVERED).stream().collect(Collectors.toMap(
                row -> (UUID) row[0], row -> new Delivered(((Number) row[1]).longValue(),
                        row[2] == null ? BigDecimal.ZERO : (BigDecimal) row[2])));
    }

    private AdminWarehouseDTO.Summary summary(Warehouse w, Activity activity, Delivered delivered,
                                               Instant since) {
        var user = w.getUserAccount();
        Instant last = activity == null ? null : activity.lastOrderAt();
        return new AdminWarehouseDTO.Summary(w.getId(), user.getId(), w.getWarehouseName(),
                w.getFullName(), user.getEmail(), w.getPhone(), w.getAddress(),
                w.getGovernorate() == null ? null : w.getGovernorate().name(),
                w.getLicenseNumber(), user.getStatus() == null ? "PENDING" : user.getStatus().name(),
                user.isEmailVerified(), activity == null ? 0 : activity.orders(),
                delivered == null ? 0 : delivered.count(),
                delivered == null ? BigDecimal.ZERO : delivered.gmv(),
                last, last != null && !last.isBefore(since));
    }

    private VerificationStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank() || raw.equalsIgnoreCase("ALL")) return null;
        try { return VerificationStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status filter");
        }
    }
}
