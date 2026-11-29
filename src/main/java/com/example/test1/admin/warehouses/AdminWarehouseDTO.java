package com.example.test1.admin.warehouses;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AdminWarehouseDTO {
    private AdminWarehouseDTO() {}

    public record Summary(
            UUID id, UUID userAccountId, String warehouseName, String ownerName,
            String email, String phone, String address, String governorate,
            String licenseNumber, String status, boolean emailVerified,
            long totalOrders, long deliveredOrders, BigDecimal deliveredGmv,
            Instant lastOrderAt, boolean activeLast30Days) {}

    public record PageResult(List<Summary> items, int page, int size,
                             long totalElements, int totalPages) {}

    public record Stats(long total, long pending, long approved,
                        long rejected, long suspended, long activeLast30Days) {}

    public record ReviewEvent(String fromStatus, String toStatus,
                              String reason, String adminEmail, Instant createdAt) {}

    public record Details(Summary warehouse, String professionalLicenseImageUrl,
                          String idCardFrontImageUrl, String idCardBackImageUrl,
                          List<ReviewEvent> reviewHistory) {}

    public record ChangeStatusRequest(String status, String reason) {}
}
