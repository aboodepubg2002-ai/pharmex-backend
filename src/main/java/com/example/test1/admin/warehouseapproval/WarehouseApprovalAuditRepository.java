package com.example.test1.admin.warehouseapproval;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface WarehouseApprovalAuditRepository extends JpaRepository<WarehouseApprovalAudit, UUID> {}
