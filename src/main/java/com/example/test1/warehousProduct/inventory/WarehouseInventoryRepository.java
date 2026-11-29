package com.example.test1.warehousProduct.inventory;

import com.example.test1.categories.Category;
import com.example.test1.product.Product;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehousProduct.WarehouseProduct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Queries for catalog + listings. Product's JPA entity is Product; listing entity is warehouse_product. */
@Repository
public class WarehouseInventoryRepository {
    @PersistenceContext
    private EntityManager em;

    public Optional<Warehouse> findWarehouseForEmail(String email) {
        return em.createQuery("""
                select w from Warehouse w join w.userAccount a
                where lower(a.email) = lower(:email)
                """, Warehouse.class)
                .setParameter("email", email)
                .setMaxResults(1).getResultStream().findFirst();
    }

    // Serialize Add/Reactivate operations for a given warehouse; a DB unique index is still recommended.
    public Warehouse lockWarehouse(UUID id) {
        return em.find(Warehouse.class, id, LockModeType.PESSIMISTIC_WRITE);
    }

    public WarehouseProduct lockListing(UUID id) {
        return em.find(WarehouseProduct.class, id, LockModeType.PESSIMISTIC_WRITE);
    }

    public Optional<Product> findProduct(UUID id) {
        return Optional.ofNullable(em.find(Product.class, id));
    }

    /**
     * Load up to 2 matches to detect pre-existing duplicate records.
     * Never guess which historical listing to reactivate.
     */
    public List<WarehouseProduct> findListingsByWarehouseAndProduct(UUID warehouseId, UUID productId) {
        return em.createQuery("""
                select wp from warehouse_product wp
                where wp.wareHouse.id = :warehouseId and wp.product.id = :productId
                """, WarehouseProduct.class)
                .setParameter("warehouseId", warehouseId)
                .setParameter("productId", productId)
                .setMaxResults(2).getResultList();
    }

    public boolean isSellerManagedProduct(UUID productId) {
        return em.createQuery("""
            select count(wp) from warehouse_product wp
            where wp.product.id = :productId and wp.sellerManaged = true
            """, Long.class)
            .setParameter("productId", productId).getSingleResult() > 0;
    }

    public void persist(WarehouseProduct listing) {
        em.persist(listing);
    }

    public List<Category> categories() {
        return em.createQuery("select c from Category c order by c.nameAr asc", Category.class)
                .getResultList();
    }

    public PageResult<WarehouseProduct> listings(
            UUID warehouseId, String search, UUID categoryId, String stock, int page, int size) {
        StringBuilder where = new StringBuilder(" where wp.wareHouse.id = :warehouseId and wp.active = true ");
        if (categoryId != null) where.append(" and p.category.id = :categoryId ");
        if (search != null && !search.isBlank()) {
            where.append(" and (lower(p.nameAr) like :search escape '!' or lower(p.nameEn) like :search escape '!') ");
        }
        switch (stock) {
            case "AVAILABLE" -> where.append(" and wp.quantity > 0 ");
            case "LOW" -> where.append(" and wp.quantity between 1 and 10 ");
            case "OUT" -> where.append(" and wp.quantity = 0 ");
            default -> { /* ALL */ }
        }
        String jpql = "select wp from warehouse_product wp join fetch wp.product p join fetch p.category "
                + where + " order by p.nameAr asc, wp.id asc";
        String countJpql = "select count(wp) from warehouse_product wp join wp.product p " + where;
        TypedQuery<WarehouseProduct> rows = em.createQuery(jpql, WarehouseProduct.class);
        TypedQuery<Long> count = em.createQuery(countJpql, Long.class);
        bind(rows, warehouseId, categoryId, search);
        bind(count, warehouseId, categoryId, search);
        long total = count.getSingleResult();
        List<WarehouseProduct> items = rows.setFirstResult(page * size).setMaxResults(size).getResultList();
        return new PageResult<>(items, total);
    }

    public PageResult<Product> catalog(
            UUID warehouseId, String search, UUID categoryId, int page, int size) {
        // Exclude only *active* listings; archived ones are eligible for reactivation.
        StringBuilder where = new StringBuilder("""
                where p.active = true
                and not exists (select seller.id from warehouse_product seller
                                where seller.product.id = p.id and seller.sellerManaged = true)
                and not exists (
                    select wp.id from warehouse_product wp
                    where wp.product.id = p.id and wp.wareHouse.id = :warehouseId
                    and wp.active = true
                )
                """);
        if (categoryId != null) where.append(" and p.category.id = :categoryId ");
        if (search != null && !search.isBlank()) {
            where.append(" and (lower(p.nameAr) like :search escape '!' or lower(p.nameEn) like :search escape '!') ");
        }
        TypedQuery<Product> rows = em.createQuery(
                "select p from Product p join fetch p.category " + where + " order by p.nameAr asc, p.id asc",
                Product.class);
        TypedQuery<Long> count = em.createQuery(
                "select count(p) from Product p " + where, Long.class);
        bind(rows, warehouseId, categoryId, search);
        bind(count, warehouseId, categoryId, search);
        long total = count.getSingleResult();
        List<Product> items = rows.setFirstResult(page * size).setMaxResults(size).getResultList();
        return new PageResult<>(items, total);
    }

    private void bind(TypedQuery<?> query, UUID warehouseId, UUID categoryId, String search) {
        query.setParameter("warehouseId", warehouseId);
        if (categoryId != null) query.setParameter("categoryId", categoryId);
        if (search != null && !search.isBlank()) {
            // Escape LIKE wildcard characters from user input to avoid accidental mass matches.
            String value = search.trim().toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");
            query.setParameter("search", "%" + value + "%");
        }
    }

    public long count(UUID warehouseId, String predicate) {
        // Predicate is selected ONLY from service constants below, never derived from request text.
        String jpql = "select count(wp) from warehouse_product wp where wp.wareHouse.id = :id "
                + "and wp.active = true " + predicate;
        return em.createQuery(jpql, Long.class).setParameter("id", warehouseId).getSingleResult();
    }

    public record PageResult<T>(List<T> items, long total) {}
}
