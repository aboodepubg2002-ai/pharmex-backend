package com.example.test1.warehouse.home;

import com.example.test1.order.Order;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehousProduct.WarehouseProduct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read queries for the authenticated warehouse dashboard only. */
@Repository
public class WarehouseHomeRepository {
    @PersistenceContext
    private EntityManager entityManager;

    public Optional<Warehouse> findWarehouseForEmail(String email) {
        return entityManager.createQuery("""
                select w from Warehouse w
                join w.userAccount ua
                where ua.email = :email
                """, Warehouse.class)
                .setParameter("email", email)
                .getResultStream()
                .findFirst();
    }

    public long countListings(UUID warehouseId) {
        return entityManager.createQuery("""
                select count(wp) from warehouse_product wp
                where wp.wareHouse.id = :warehouseId and wp.active = true
                """, Long.class)
                .setParameter("warehouseId", warehouseId)
                .getSingleResult();
    }

    public long countLowStock(UUID warehouseId, int threshold) {
        return entityManager.createQuery("""
                select count(wp) from warehouse_product wp
                where wp.wareHouse.id = :warehouseId and wp.active = true
                  and wp.quantity > 0 and wp.quantity <= :threshold
                  and wp.product.active = true
                """, Long.class)
                .setParameter("warehouseId", warehouseId)
                .setParameter("threshold", threshold)
                .getSingleResult();
    }

    public long countOutOfStock(UUID warehouseId) {
        return entityManager.createQuery("""
                select count(wp) from warehouse_product wp
                where wp.wareHouse.id = :warehouseId and wp.active = true and wp.quantity <= 0
                """, Long.class)
                .setParameter("warehouseId", warehouseId)
                .getSingleResult();
    }

    public long countOrderStatus(UUID warehouseId, Order.Status status) {
        return entityManager.createQuery("""
                select count(o) from Order o
                where o.warehouse.id = :warehouseId and o.status = :status
                """, Long.class)
                .setParameter("warehouseId", warehouseId)
                .setParameter("status", status)
                .getSingleResult();
    }

    public long countOrdersInProgress(UUID warehouseId) {
        return entityManager.createQuery("""
                select count(o) from Order o
                where o.warehouse.id = :warehouseId and o.status in :statuses
                """, Long.class)
                .setParameter("warehouseId", warehouseId)
                .setParameter("statuses", List.of(
                        Order.Status.ACCEPTED,
                        Order.Status.PREPARING,
                        Order.Status.SHIPPED))
                .getSingleResult();
    }

    public List<Order> findRecentOrders(UUID warehouseId) {
        // No collection fetch join with setMaxResults (avoids in-memory pagination).
        return entityManager.createQuery("""
                select o from Order o
                join fetch o.pharmacy
                where o.warehouse.id = :warehouseId
                order by o.createdAt desc, o.id desc
                """, Order.class)
                .setParameter("warehouseId", warehouseId)
                .setMaxResults(5)
                .getResultList();
    }

    public List<WarehouseProduct> findProductsPreview(UUID warehouseId) {
        // Entity name is 'warehouse_product' in the uploaded WarehouseProduct.java.
        return entityManager.createQuery("""
                select wp from warehouse_product wp
                join fetch wp.product p
                where wp.wareHouse.id = :warehouseId and wp.active = true
                order by p.createdAt desc, wp.id desc
                """, WarehouseProduct.class)
                .setParameter("warehouseId", warehouseId)
                .setMaxResults(6)
                .getResultList();
    }
}
