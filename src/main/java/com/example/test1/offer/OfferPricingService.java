package com.example.test1.offer;

import com.example.test1.warehousProduct.WarehouseProduct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One price-calculation rule, reused by pharmacy browsing and atomic checkout. */
@Service
public class OfferPricingService {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private final OfferRepository repository;

    public OfferPricingService(OfferRepository repository) { this.repository = repository; }

    public BigDecimal discounted(BigDecimal base, BigDecimal percent) {
        return base.multiply(HUNDRED.subtract(percent))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public Quote quote(WarehouseProduct listing, Instant now) {
        Offer active = repository.activeOffer(listing.getId(), now).orElse(null);
        return build(listing.getPrice(), active);
    }

    @Transactional(readOnly = true)
    public Map<UUID, Quote> quotes(List<WarehouseProduct> listings, Instant now) {
        List<UUID> ids = listings.stream().map(WarehouseProduct::getId).toList();
        Map<UUID, Offer> found = new HashMap<>();
        for (Offer o : repository.activeOffers(ids, now)) {
            found.putIfAbsent(o.getWarehouseProduct().getId(), o);
        }
        Map<UUID, Quote> result = new HashMap<>();
        for (WarehouseProduct listing : listings) {
            result.put(listing.getId(), build(listing.getPrice(), found.get(listing.getId())));
        }
        return result;
    }

    private Quote build(BigDecimal base, Offer active) {
        BigDecimal original = base.setScale(2, RoundingMode.HALF_UP);
        if (active == null) return new Quote(original, original, BigDecimal.ZERO, null, null);
        return new Quote(original, discounted(original, active.getDiscountPercentage()),
                active.getDiscountPercentage(), active.getId(), active.getEndAt());
    }

    public record Quote(BigDecimal originalPrice, BigDecimal effectivePrice,
                        BigDecimal discountPercentage, UUID offerId, Instant offerEndAt) {}
}
