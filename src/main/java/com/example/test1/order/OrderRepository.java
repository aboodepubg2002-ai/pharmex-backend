package com.example.test1.order;

import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.warehousProduct.WarehouseProduct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

@Repository
public class OrderRepository {
    @PersistenceContext
    private EntityManager em;

    public Optional<Pharmacy> findPharmacyByEmail(String email) {
        // Java property is UserAccount.email even if the SQL column is named username.
        return em.createQuery("""
                SELECT p FROM Pharmacy p JOIN p.userAccount u
                WHERE LOWER(u.email) = LOWER(:email)
                """, Pharmacy.class)
                .setParameter("email", email)
                .setMaxResults(1)
                .getResultStream().findFirst();
    }

    /** Locks the listing row until the enclosing order transaction commits. */
    public Optional<WarehouseProduct> lockListing(UUID listingId) {
        return Optional.ofNullable(
                em.find(WarehouseProduct.class, listingId, LockModeType.PESSIMISTIC_WRITE));
    }

    public List<Order> findRecentPharmacyOrders(UUID pharmacyId) {
        // Two queries avoid pagination with JOIN FETCH on a collection.
        List<UUID> ids = em.createQuery("""
                SELECT o.id FROM Order o
                WHERE o.pharmacy.id = :pharmacyId
                ORDER BY o.createdAt DESC
                """, UUID.class)
                .setParameter("pharmacyId", pharmacyId)
                .setMaxResults(50)
                .getResultList();
        if (ids.isEmpty()) return List.of();
        return em.createQuery("""
                SELECT DISTINCT o FROM Order o
                JOIN FETCH o.warehouse
                LEFT JOIN FETCH o.items
                WHERE o.id IN :ids
                ORDER BY o.createdAt DESC
                """, Order.class)
                .setParameter("ids", ids)
                .getResultList();
    }

    public void save(Order order) {
        em.persist(order); // cascade=ALL persists OrderItem records
    }
}
