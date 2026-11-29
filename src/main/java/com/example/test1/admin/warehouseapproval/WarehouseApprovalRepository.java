package com.example.test1.admin.warehouseapproval;

import com.example.test1.userAccount.VerificationStatus;
import com.example.test1.warehouse.Warehouse;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface WarehouseApprovalRepository extends JpaRepository<Warehouse, UUID> {
    @Query(value = "select w from Warehouse w join fetch w.userAccount u where u.status = :status",
           countQuery = "select count(w) from Warehouse w join w.userAccount u where u.status = :status")
    Page<Warehouse> findByAccountStatus(@Param("status") VerificationStatus status, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Warehouse w where w.id = :id")
    Optional<Warehouse> lockWarehouse(@Param("id") UUID id);
}
