package com.example.test1.admin.warehouses;

import com.example.test1.order.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AdminWarehouseOrderRepository extends JpaRepository<Order, UUID> {
    @Query("""
        select o.warehouse.id, count(o), max(o.createdAt)
        from Order o where o.warehouse.id in :ids
        group by o.warehouse.id
        """)
    List<Object[]> activity(@Param("ids") Collection<UUID> ids);

    @Query("""
        select o.warehouse.id, count(o), sum(o.totalAmount)
        from Order o where o.warehouse.id in :ids and o.status = :status
        group by o.warehouse.id
        """)
    List<Object[]> deliveredTotals(@Param("ids") Collection<UUID> ids,
                                   @Param("status") Order.Status status);

    @Query("select count(distinct o.warehouse.id) from Order o where o.createdAt >= :since")
    long activeLast30Days(@Param("since") Instant since);
}
