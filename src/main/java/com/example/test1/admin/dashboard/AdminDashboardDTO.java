package com.example.test1.admin.dashboard;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** All dashboard figures are aggregated from the existing Order entity. */
public record AdminDashboardDTO(
        Instant generatedAt, String zoneId, String viewerEmail,
        Metrics metrics, List<DailyOrders> ordersLast7Days,
        List<StatusCount> ordersByStatus, List<RecentOrder> recentOrders
) {
    public record Metrics(long ordersToday, long ordersThisWeek,
                          BigDecimal deliveredGmv, long activePharmacies30d,
                          long activeWarehouses30d) {}
    public record DailyOrders(LocalDate date, long orders) {}
    public record StatusCount(String status, long count) {}
    public record RecentOrder(UUID id, String pharmacyName, String warehouseName,
                              String status, BigDecimal amount, Instant createdAt) {}
}
