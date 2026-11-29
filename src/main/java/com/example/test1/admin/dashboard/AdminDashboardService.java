package com.example.test1.admin.dashboard;

import com.example.test1.order.Order;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@Service
public class AdminDashboardService {
    private final AdminDashboardOrderRepository orders;
    private final ZoneId zone;

    public AdminDashboardService(
            AdminDashboardOrderRepository orders,
            @Value("${dawakom.dashboard.zone-id:Asia/Damascus}") String zoneId) {
        this.orders = orders;
        this.zone = ZoneId.of(zoneId);
    }

    @Transactional(readOnly = true)
    public AdminDashboardDTO overview(String adminEmail) {
        LocalDate today = LocalDate.now(zone);
        Instant tomorrowStart = start(today.plusDays(1));
        Instant weekStart = start(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
        Instant activeSince = ZonedDateTime.now(zone).minusDays(30).toInstant();

        var metrics = new AdminDashboardDTO.Metrics(
                orders.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(start(today), tomorrowStart),
                orders.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(weekStart, tomorrowStart),
                zeroIfNull(orders.totalAmountForStatus(Order.Status.DELIVERED)),
                orders.activePharmaciesSince(activeSince),
                orders.activeWarehousesSince(activeSince)
        );

        var days = new ArrayList<AdminDashboardDTO.DailyOrders>();
        for (int back = 6; back >= 0; back--) {
            LocalDate date = today.minusDays(back);
            days.add(new AdminDashboardDTO.DailyOrders(date,
                    orders.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                            start(date), start(date.plusDays(1)))));
        }

        Map<String, Long> statusCounts = new LinkedHashMap<>();
        Arrays.stream(Order.Status.values()).forEach(s -> statusCounts.put(s.name(), 0L));
        for (Object[] value : orders.countsGroupedByStatus()) {
            if (value[0] != null && value[1] instanceof Number count) {
                statusCounts.put(((Order.Status) value[0]).name(), count.longValue());
            }
        }
        List<AdminDashboardDTO.StatusCount> byStatus = statusCounts.entrySet().stream()
                .map(e -> new AdminDashboardDTO.StatusCount(e.getKey(), e.getValue())).toList();

        var recent = orders.findTop8ByOrderByCreatedAtDesc().stream()
                .map(o -> new AdminDashboardDTO.RecentOrder(
                        o.getId(), o.getPharmacy().getPharmacyName(),
                        o.getWarehouse().getWarehouseName(), o.getStatus().name(),
                        zeroIfNull(o.getTotalAmount()), o.getCreatedAt()))
                .toList();

        return new AdminDashboardDTO(Instant.now(), zone.getId(), adminEmail,
                metrics, days, byStatus, recent);
    }

    private Instant start(LocalDate date) { return date.atStartOfDay(zone).toInstant(); }
    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
