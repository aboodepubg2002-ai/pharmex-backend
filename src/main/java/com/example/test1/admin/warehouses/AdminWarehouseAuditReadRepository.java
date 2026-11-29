package com.example.test1.admin.warehouses;

import com.example.test1.admin.warehouseapproval.WarehouseApprovalAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AdminWarehouseAuditReadRepository extends JpaRepository<WarehouseApprovalAudit, UUID> {
    @Query("select a.oldStatus, a.newStatus, a.reason, a.adminEmail, a.createdAt from WarehouseApprovalAudit a where a.warehouseId = :id order by a.createdAt desc")
    List<Object[]> history(@Param("id") UUID warehouseId);
}
