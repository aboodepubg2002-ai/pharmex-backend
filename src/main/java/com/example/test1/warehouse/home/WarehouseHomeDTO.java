package com.example.test1.warehouse.home;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Response-only DTOs: never expose sensitive Warehouse or UserAccount entities. */
public final class WarehouseHomeDTO {
    private WarehouseHomeDTO() {}

    public record WarehouseSummary(UUID id, String name, String governorate) {}

    public record Summary(
            long totalListings,
            long lowStockListings,
            long outOfStockListings,
            long pendingOrders,
            long inProgressOrders
    ) {}

    public record RecentOrder(
            UUID orderId,
            String pharmacyName,
            String status,
            Instant createdAt,
            BigDecimal totalAmount,
            int itemCount
    ) {}

    public record ProductPreview(
            UUID warehouseProductId,
            UUID productId,
            String nameAr,
            String nameEn,
            String imageUrl,
            BigDecimal price,
            int quantity,
            boolean active
    ) {}

    public record HomeResponse(
            WarehouseSummary warehouse,
            Summary summary,
            int lowStockThreshold,
            List<RecentOrder> recentOrders,
            List<ProductPreview> products
    ) {}
}
