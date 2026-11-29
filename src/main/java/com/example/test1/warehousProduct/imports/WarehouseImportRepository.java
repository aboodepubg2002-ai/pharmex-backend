package com.example.test1.warehousProduct.imports;

import com.example.test1.product.Product;
import com.example.test1.categories.Category;
import com.example.test1.warehousProduct.WarehouseProduct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class WarehouseImportRepository {
    @PersistenceContext private EntityManager em;

    public Category category(UUID id) { return id == null ? null : em.find(Category.class,id); }
    public Product createProduct(Product p) { em.persist(p); return p; }

    public void save(WarehouseImportBatch batch) { if (batch.getId() == null) em.persist(batch); }

    public WarehouseImportBatch batch(UUID id, boolean lock) {
        return lock ? em.find(WarehouseImportBatch.class, id, LockModeType.PESSIMISTIC_WRITE)
                    : em.find(WarehouseImportBatch.class, id);
    }

    public List<WarehouseImportBatch> recent(UUID warehouseId) {
        return em.createQuery("""
                select b from WarehouseImportBatch b
                where b.warehouse.id = :warehouseId
                order by b.createdAt desc
                """, WarehouseImportBatch.class)
                .setParameter("warehouseId", warehouseId).setMaxResults(10).getResultList();
    }

    /** One catalog query per batch analysis, not one query per uploaded row. */
    public List<Product> catalog() {
        return em.createQuery("select p from Product p where p.active = true", Product.class)
                .getResultList();
    }

    /** Load current warehouse listing snapshot without N+1 queries. */
    public List<Product> findCatalog(String search, int page) {
        String value = search == null ? "" : search.trim().toLowerCase(java.util.Locale.ROOT);
        if (value.length() > 100 || page < 0 || page > 1000)
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "Invalid catalog search");
        value = value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return em.createQuery("""
                select p from Product p where p.active = true
                and (lower(p.nameAr) like :search escape '!' or lower(p.nameEn) like :search escape '!')
                order by p.nameAr asc, p.id asc
                """, Product.class)
                .setParameter("search", "%" + value + "%")
                .setFirstResult(page * 20).setMaxResults(21).getResultList();
    }

    public List<WarehouseProduct> warehouseListings(UUID warehouseId) {
        return em.createQuery("""
                select wp from warehouse_product wp
                where wp.wareHouse.id = :warehouseId
                """, WarehouseProduct.class)
                .setParameter("warehouseId", warehouseId).getResultList();
    }
}
