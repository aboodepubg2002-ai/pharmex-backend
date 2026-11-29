package com.example.test1.pharmacy.itemdetails;

import com.example.test1.warehousProduct.WarehouseProduct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class ItemDetailsRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public Optional<WarehouseProduct> findActiveListingById(UUID listingId) {
        // WarehouseProduct uses @Entity(name = "warehouse_product").
        return entityManager.createQuery("""
                SELECT wp FROM warehouse_product wp
                JOIN FETCH wp.product p
                JOIN FETCH p.category c
                JOIN FETCH wp.wareHouse w
                WHERE wp.id = :listingId
                  AND p.active = true AND wp.active = true
                """, WarehouseProduct.class)
                .setParameter("listingId", listingId)
                .setMaxResults(1)
                .getResultStream()
                .findFirst();
    }
}
