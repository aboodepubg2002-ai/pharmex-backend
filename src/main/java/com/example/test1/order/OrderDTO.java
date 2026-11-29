package com.example.test1.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** API contract; input deliberately excludes price and pharmacy identity. */
public final class OrderDTO {
    private OrderDTO() {}

    public record CheckoutLine(UUID warehouseProductId, Integer quantity, BigDecimal expectedUnitPrice) {}
    public record CheckoutRequest(List<CheckoutLine> items) {}

    public record OrderLineResponse(
            UUID warehouseProductId,
            String nameAr,
            String nameEn,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {}

    public record OrderResponse(
            UUID orderId,
            UUID warehouseId,
            String warehouseName,
            String status,
            Instant createdAt,
            BigDecimal totalAmount,
            List<OrderLineResponse> items
    ) {}

    public record CheckoutResponse(List<OrderResponse> orders, BigDecimal grandTotal) {}
}
