package com.example.test1.order.warehouse;

import com.example.test1.order.Order;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehousProduct.WarehouseProduct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class WarehouseOrdersRepository {
    @PersistenceContext
    private EntityManager em;

    public Optional<Warehouse> findWarehouseForAccount(String email) {
        return em.createQuery("""
                SELECT w FROM Warehouse w JOIN w.userAccount u
                WHERE LOWER(u.email) = LOWER(:email)
                """, Warehouse.class)
                .setParameter("email", email)
                .setMaxResults(1)
                .getResultStream().findFirst();
    }

    /** Restrict queries to the logged-in warehouse, not a warehouseId from the client. */
    public List<Order> findRecentForWarehouse(UUID warehouseId) {
        List<UUID> ids = em.createQuery("""
                SELECT o.id FROM Order o
                WHERE o.warehouse.id = :warehouseId
                ORDER BY o.createdAt DESC, o.id DESC
                """, UUID.class)
                .setParameter("warehouseId", warehouseId)
                .setMaxResults(100)
                .getResultList();
        if (ids.isEmpty()) return List.of();
        return em.createQuery("""
                SELECT DISTINCT o FROM Order o
                JOIN FETCH o.pharmacy
                LEFT JOIN FETCH o.items
                WHERE o.id IN :ids
                """, Order.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    public Optional<Order> findDetails(UUID orderId, UUID warehouseId) {
        return em.createQuery("""
                SELECT DISTINCT o FROM Order o
                JOIN FETCH o.pharmacy
                LEFT JOIN FETCH o.items
                WHERE o.id = :orderId AND o.warehouse.id = :warehouseId
                """, Order.class)
                .setParameter("orderId", orderId)
                .setParameter("warehouseId", warehouseId)
                .getResultStream().findFirst();
    }

    /** A row lock prevents simultaneous acceptance/rejection and double stock release. */
    public Optional<Order> lockOrder(UUID orderId) {
        return Optional.ofNullable(em.find(Order.class, orderId, LockModeType.PESSIMISTIC_WRITE));
    }

    public Optional<WarehouseProduct> lockProduct(UUID listingId) {
        return Optional.ofNullable(em.find(WarehouseProduct.class, listingId, LockModeType.PESSIMISTIC_WRITE));
    }
}
