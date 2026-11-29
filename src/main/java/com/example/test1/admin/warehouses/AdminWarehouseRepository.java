package com.example.test1.admin.warehouses;

import com.example.test1.userAccount.VerificationStatus;
import com.example.test1.warehouse.Warehouse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AdminWarehouseRepository extends JpaRepository<Warehouse, UUID> {
    @EntityGraph(attributePaths = "userAccount")
    @Query(value = """
        select w from Warehouse w join w.userAccount u
        where (:status is null or u.status = :status)
          and (:pattern = '%' or
               lower(w.warehouseName) like :pattern or
               lower(w.fullName) like :pattern or
               lower(u.email) like :pattern or
               lower(w.phone) like :pattern or
               lower(w.licenseNumber) like :pattern)
        order by w.warehouseName, w.id
        """,
        countQuery = """
        select count(w) from Warehouse w join w.userAccount u
        where (:status is null or u.status = :status)
          and (:pattern = '%' or
               lower(w.warehouseName) like :pattern or
               lower(w.fullName) like :pattern or
               lower(u.email) like :pattern or
               lower(w.phone) like :pattern or
               lower(w.licenseNumber) like :pattern)
        """)
    Page<Warehouse> search(@Param("status") VerificationStatus status,
                           @Param("pattern") String pattern, Pageable pageable);

    @EntityGraph(attributePaths = "userAccount")
    @Query("select w from Warehouse w where w.id = :id")
    Optional<Warehouse> findDetails(@Param("id") UUID id);

    @Query("select u.status, count(w) from Warehouse w join w.userAccount u group by u.status")
    List<Object[]> countsByStatus();
}
