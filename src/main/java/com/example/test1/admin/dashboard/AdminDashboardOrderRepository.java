package com.example.test1.admin.dashboard;

import com.example.test1.order.Order;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AdminDashboardOrderRepository extends JpaRepository<Order, UUID> {
    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant start, Instant end);

    @Query("select count(distinct o.pharmacy.id) from Order o where o.createdAt >= :since")
    long activePharmaciesSince(@Param("since") Instant since);

    @Query("select count(distinct o.warehouse.id) from Order o where o.createdAt >= :since")
    long activeWarehousesSince(@Param("since") Instant since);

    @Query("select sum(o.totalAmount) from Order o where o.status = :status")
    BigDecimal totalAmountForStatus(@Param("status") Order.Status status);

    @Query("select o.status, count(o) from Order o group by o.status")
    List<Object[]> countsGroupedByStatus();

    @EntityGraph(attributePaths = {"pharmacy", "warehouse"})
    List<Order> findTop8ByOrderByCreatedAtDesc();
}
