package com.example.test1.order.warehouse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Warehouse-facing API contracts. No user-supplied warehouseId is trusted. */
public final class WarehouseOrdersDTO {
    private WarehouseOrdersDTO() {}

    public record OrderSummary(
            UUID orderId,
            String pharmacyName,
            String status,
            Instant createdAt,
            BigDecimal totalAmount,
            int productLines,
            int totalQuantity) {}

    public record OrderLine(
            UUID warehouseProductId,
            String nameAr,
            String nameEn,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal) {}

    public record OrderDetails(
            UUID orderId,
            String pharmacyName,
            String pharmacyAddress,
            String pharmacyGovernorate,
            String pharmacyPhone,
            String status,
            String rejectionReason,
            Instant createdAt,
            BigDecimal totalAmount,
            List<OrderLine> items) {}

    /** Allowed statuses validated by the service, not blindly accepted. */
    public record ChangeStatusRequest(String status, String rejectionReason) {}
}
