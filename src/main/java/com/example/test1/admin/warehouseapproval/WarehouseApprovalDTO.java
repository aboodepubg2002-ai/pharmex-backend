package com.example.test1.admin.warehouseapproval;

import java.util.List;
import java.util.UUID;

public final class WarehouseApprovalDTO {
    private WarehouseApprovalDTO() {}

    public record Decision(String status, String reason) {}
    public record WarehouseSummary(UUID id, String warehouseName,
                                   String email, String licenseNumber, boolean emailVerified,
                                   String status, String licenseDocumentReference) {}
    public record PageResult(List<WarehouseSummary> items, int page, int size,
                             long totalElements, int totalPages) {}
}
