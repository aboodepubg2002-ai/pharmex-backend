package com.example.test1.offer;

import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehousProduct.WarehouseProduct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Repository
public class OfferRepository {
    @PersistenceContext
    private EntityManager em;

    public Optional<Warehouse> warehouseForEmail(String email) {
        return em.createQuery("""
                select w from Warehouse w join w.userAccount u
                where lower(u.email) = lower(:email)
                """, Warehouse.class)
                .setParameter("email", email).setMaxResults(1)
                .getResultStream().findFirst();
    }

    /** All writes lock listing BEFORE accessing/changing an offer. */
    public WarehouseProduct lockListing(UUID id) {
        return em.find(WarehouseProduct.class, id, LockModeType.PESSIMISTIC_WRITE);
    }

    public Offer find(UUID id) { return em.find(Offer.class, id); }

    public Offer lockOffer(UUID id) {
        return em.find(Offer.class, id, LockModeType.PESSIMISTIC_WRITE);
    }

    public void save(Offer offer) { em.persist(offer); }

    /** A.start < B.end && A.end > B.start implements [start,end) overlap. */
    public boolean overlaps(UUID listingId, UUID excludingId, Instant start, Instant end) {
        String hql = """
                select o.id from Offer o
                where o.warehouseProduct.id = :listingId and o.active = true
                and o.startAt < :endAt and o.endAt > :startAt
                """;
        if (excludingId != null) hql += " and o.id <> :excludingId";
        var query = em.createQuery(hql, UUID.class)
                .setParameter("listingId", listingId)
                .setParameter("startAt", start)
                .setParameter("endAt", end)
                .setMaxResults(1);
        if (excludingId != null) query.setParameter("excludingId", excludingId);
        return !query.getResultList().isEmpty();
    }

    public PageResult<Offer> offers(UUID warehouseId, String status, String search,
                                    Instant now, int page, int size) {
        StringBuilder where = new StringBuilder(" where w.id = :warehouseId ");
        switch (status) {
            case "ACTIVE" -> where.append(" and o.active = true and o.startAt <= :now and o.endAt > :now ");
            case "UPCOMING" -> where.append(" and o.active = true and o.startAt > :now ");
            case "EXPIRED" -> where.append(" and o.active = true and o.endAt <= :now ");
            case "DISABLED" -> where.append(" and o.active = false ");
            default -> { /* ALL */ }
        }
        if (!search.isBlank()) {
            where.append(" and (lower(p.nameAr) like :search escape '!' " +
                         "or lower(p.nameEn) like :search escape '!') ");
        }
        String joins = " from Offer o join o.warehouseProduct wp join wp.product p join wp.wareHouse w ";
        TypedQuery<Offer> rows = em.createQuery(
                "select o from Offer o join fetch o.warehouseProduct wp " +
                "join fetch wp.product p join fetch wp.wareHouse w " + where +
                " order by o.createdAt desc, o.id desc", Offer.class);
        TypedQuery<Long> counts = em.createQuery("select count(o) " + joins + where, Long.class);
        bind(rows, warehouseId, status, search, now);
        bind(counts, warehouseId, status, search, now);
        long total = counts.getSingleResult();
        return new PageResult<>(rows.setFirstResult(page * size).setMaxResults(size).getResultList(), total);
    }

    private void bind(TypedQuery<?> q, UUID warehouseId, String status, String search, Instant now) {
        q.setParameter("warehouseId", warehouseId);
        if (status.equals("ACTIVE") || status.equals("UPCOMING") || status.equals("EXPIRED")) {
            q.setParameter("now", now);
        }
        if (!search.isBlank()) {
            String escaped = search.toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");
            q.setParameter("search", "%" + escaped + "%");
        }
    }

    /** Single active offer for checkout/item details; overlaps are disallowed by write service. */
    public Optional<Offer> activeOffer(UUID listingId, Instant now) {
        return em.createQuery("""
                select o from Offer o where o.warehouseProduct.id = :listingId
                and o.active = true and o.startAt <= :now and o.endAt > :now
                order by o.discountPercentage desc, o.createdAt desc
                """, Offer.class)
                .setParameter("listingId", listingId).setParameter("now", now)
                .setMaxResults(1).getResultStream().findFirst();
    }

    /** Batch-fetch active discounts for a pharmacy home list (avoids N+1). */
    public List<Offer> activeOffers(List<UUID> listingIds, Instant now) {
        if (listingIds.isEmpty()) return List.of();
        return em.createQuery("""
                select o from Offer o
                where o.warehouseProduct.id in :ids
                and o.active = true and o.startAt <= :now and o.endAt > :now
                order by o.discountPercentage desc
                """, Offer.class)
                .setParameter("ids", listingIds).setParameter("now", now).getResultList();
    }

    public record PageResult<T>(List<T> items, long total) {}
}
