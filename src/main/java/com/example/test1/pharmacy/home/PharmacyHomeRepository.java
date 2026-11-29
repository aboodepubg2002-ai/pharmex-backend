package com.example.test1.pharmacy.home;

import com.example.test1.categories.Category;
import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.warehousProduct.WarehouseProduct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PharmacyHomeRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public Optional<Pharmacy> findPharmacyByAccountEmail(String email) {
        // UserAccount property is 'email' even if its database column is 'username'.
        return entityManager.createQuery("""
                    SELECT p FROM Pharmacy p
                    JOIN p.userAccount u
                    WHERE LOWER(u.email) = LOWER(:email)
                    """, Pharmacy.class)
                .setParameter("email", email)
                .setMaxResults(1)
                .getResultStream()
                .findFirst();
    }

    public List<Category> findCategories() {
        return entityManager.createQuery("""
                    SELECT c FROM Category c
                    ORDER BY c.nameAr ASC
                    """, Category.class)
                .getResultList();
    }

    public List<WarehouseProduct> findAvailableProducts(
            UUID categoryId, String search, int limit) {
        // IMPORTANT: WarehouseProduct declares @Entity(name = "warehouse_product").
        // Its JPQL entity name is therefore 'warehouse_product', NOT 'WarehouseProduct'.
        StringBuilder jpql = new StringBuilder("""
                    SELECT wp FROM warehouse_product wp
                    JOIN FETCH wp.product p
                    JOIN FETCH p.category c
                    JOIN FETCH wp.wareHouse w
                    WHERE p.active = true AND wp.active = true AND wp.quantity > 0
                    """);

        if (categoryId != null) {
            jpql.append(" AND c.id = :categoryId");
        }
        boolean hasSearch = search != null && !search.isBlank();
        if (hasSearch) {
            jpql.append("""
                     AND (LOWER(p.nameAr) LIKE :search
                          OR LOWER(p.nameEn) LIKE :search
                          OR LOWER(w.warehouseName) LIKE :search)
                    """);
        }
        jpql.append(" ORDER BY p.createdAt DESC, p.nameAr ASC");

        TypedQuery<WarehouseProduct> query = entityManager.createQuery(
                jpql.toString(), WarehouseProduct.class);
        if (categoryId != null) query.setParameter("categoryId", categoryId);
        if (hasSearch) query.setParameter("search", "%" + search.trim().toLowerCase(java.util.Locale.ROOT) + "%");
        return query.setMaxResults(limit).getResultList();
    }
}
