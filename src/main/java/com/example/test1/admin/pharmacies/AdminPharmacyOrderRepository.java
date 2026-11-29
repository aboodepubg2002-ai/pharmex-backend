package com.example.test1.admin.pharmacies;

import com.example.test1.order.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AdminPharmacyOrderRepository extends JpaRepository<Order, UUID> {
    @Query("""
           select o.pharmacy.id, count(o), max(o.createdAt)
           from Order o where o.pharmacy.id in :ids
           group by o.pharmacy.id
           """)
    List<Object[]> activity(@Param("ids") Collection<UUID> ids);

    @Query("select count(distinct o.pharmacy.id) from Order o where o.createdAt >= :since")
    long activeLast30Days(@Param("since") Instant since);
}
