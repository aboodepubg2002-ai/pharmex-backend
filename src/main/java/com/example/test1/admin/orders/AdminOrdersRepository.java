package com.example.test1.admin.orders;

import com.example.test1.order.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface AdminOrdersRepository extends JpaRepository<Order, UUID> {
    @EntityGraph(attributePaths = {"pharmacy", "warehouse"})
    @Query(value = """
        select o from Order o join o.pharmacy p join o.warehouse w
        where (:status is null or o.status = :status)
          and (:q = '%' or lower(p.pharmacyName) like :q
                or lower(w.warehouseName) like :q)
        order by o.createdAt desc, o.id desc
        """, countQuery = """
        select count(o) from Order o join o.pharmacy p join o.warehouse w
        where (:status is null or o.status = :status)
          and (:q = '%' or lower(p.pharmacyName) like :q
                or lower(w.warehouseName) like :q)
        """)
    Page<Order> search(@Param("status") Order.Status status,
                       @Param("q") String q, Pageable pageable);

    @EntityGraph(attributePaths = {"pharmacy", "warehouse", "items"})
    @Query("select distinct o from Order o where o.id = :id")
    java.util.Optional<Order> details(@Param("id") UUID id);

    @Query("select o.status, count(o) from Order o group by o.status")
    List<Object[]> statusCounts();

    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.status = :status")
    BigDecimal sumForStatus(@Param("status") Order.Status status);
}
