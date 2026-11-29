package com.example.test1.offer;

import com.example.test1.offer.OfferDTO.*;
import com.example.test1.warehousProduct.WarehouseProduct;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class OfferService {
    private static final int MAX_PAGE_SIZE = 30;
    private final OfferRepository repository;
    private final OfferPricingService pricing;

    public OfferService(OfferRepository repository, OfferPricingService pricing) {
        this.repository = repository;
        this.pricing = pricing;
    }

    private UUID currentWarehouseId(String email) {
        if (email == null || email.isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        return repository.warehouseForEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Warehouse account required")).getId();
    }

    @Transactional(readOnly = true)
    public OffersPage list(String email, String status, String search, int page, int size) {
        UUID warehouseId = currentWarehouseId(email);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE || (long) page * size > Integer.MAX_VALUE)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pagination");
        String filter = status == null ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        if (!List.of("ALL", "ACTIVE", "UPCOMING", "EXPIRED", "DISABLED").contains(filter))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid offer status");
        String query = search == null ? "" : search.trim();
        if (query.length() > 100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search too long");
        Instant now = Instant.now();
        var result = repository.offers(warehouseId, filter, query, now, page, size);
        return new OffersPage(result.items().stream().map(o -> toResponse(o, now)).toList(),
                result.total(), page, size, ((long)page + 1) * size < result.total());
    }

    /** Locks the owning listing first so simultaneous offers for it are serialized. */
    @Transactional
    public OfferResponse create(String email, CreateOfferRequest request) {
        UUID warehouseId = currentWarehouseId(email);
        if (request == null || request.warehouseProductId() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Warehouse product required");
        WarehouseProduct listing = repository.lockListing(request.warehouseProductId());
        verifyListingOwnerAndActive(listing, warehouseId);
        BigDecimal discount = validPercent(request.discountPercentage());
        Instant now = Instant.now();
        validateInterval(request.startAt(), request.endAt(), now);
        if (repository.overlaps(listing.getId(), null, request.startAt(), request.endAt()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Another enabled offer overlaps this period");

        Offer offer = new Offer();
        offer.setWarehouseProduct(listing);
        offer.setDiscountPercentage(discount);
        offer.setStartAt(request.startAt());
        offer.setEndAt(request.endAt());
        offer.setActive(true);
        offer.setCreatedAt(now);
        repository.save(offer);
        return toResponse(offer, now);
    }

    @Transactional
    public OfferResponse update(String email, UUID id, UpdateOfferRequest request) {
        UUID warehouseId = currentWarehouseId(email);
        if (request == null || (request.discountPercentage() == null && request.startAt() == null
                && request.endAt() == null))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nothing to update");

        // Resolve listing ID without a row lock, then take locks in consistent order.
        Offer existing = repository.find(id);
        if (existing == null || !existing.getWarehouseProduct().getWareHouse().getId().equals(warehouseId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found");
        WarehouseProduct listing = repository.lockListing(existing.getWarehouseProduct().getId());
        verifyListingOwnerAndActive(listing, warehouseId);
        Offer offer = repository.lockOffer(id);
        if (offer == null || !offer.isActive())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Disabled offer cannot be edited");
        Instant now = Instant.now();
        if (!offer.getEndAt().isAfter(now))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Expired offer is history; create a new offer");

        BigDecimal discount = request.discountPercentage() != null
                ? validPercent(request.discountPercentage()) : offer.getDiscountPercentage();
        Instant start = request.startAt() != null ? request.startAt() : offer.getStartAt();
        Instant end = request.endAt() != null ? request.endAt() : offer.getEndAt();
        validateInterval(start, end, now);
        if (repository.overlaps(listing.getId(), id, start, end))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Another enabled offer overlaps this period");
        offer.setDiscountPercentage(discount);
        offer.setStartAt(start);
        offer.setEndAt(end);
        return toResponse(offer, now);
    }

    @Transactional
    public OfferResponse deactivate(String email, UUID id) {
        UUID warehouseId = currentWarehouseId(email);
        Offer existing = repository.find(id);
        if (existing == null || !existing.getWarehouseProduct().getWareHouse().getId().equals(warehouseId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found");
        WarehouseProduct listing = repository.lockListing(existing.getWarehouseProduct().getId());
        if (listing == null || !listing.getWareHouse().getId().equals(warehouseId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found");
        Offer offer = repository.lockOffer(id);
        if (offer == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found");
        offer.setActive(false); // Idempotent. Never delete historical offers.
        return toResponse(offer, Instant.now());
    }

    private void verifyListingOwnerAndActive(WarehouseProduct listing, UUID warehouseId) {
        if (listing == null || !listing.getWareHouse().getId().equals(warehouseId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Warehouse listing not found");
        if (!listing.isActive() || !listing.getProduct().isActive())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product is archived/inactive");
        if (listing.getPrice() == null || listing.getPrice().signum() <= 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product has invalid base price");
    }

    private BigDecimal validPercent(BigDecimal percent) {
        if (percent == null || percent.signum() <= 0 || percent.compareTo(BigDecimal.valueOf(100)) >= 0
                || percent.scale() > 2)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Discount must be above 0 and below 100, max 2 decimals");
        return percent.setScale(2);
    }

    private void validateInterval(Instant start, Instant end, Instant now) {
        if (start == null || end == null || !start.isBefore(end))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start must be before end");
        if (!end.isAfter(now))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer end must be in the future");
    }

    private OfferResponse toResponse(Offer offer, Instant now) {
        WarehouseProduct listing = offer.getWarehouseProduct();
        var product = listing.getProduct();
        var warehouse = listing.getWareHouse();
        String status = !offer.isActive() ? "DISABLED"
                : !offer.getEndAt().isAfter(now) ? "EXPIRED"
                : offer.getStartAt().isAfter(now) ? "UPCOMING" : "ACTIVE";
        return new OfferResponse(offer.getId(), listing.getId(), product.getId(),
                product.getNameAr(), product.getNameEn(), product.getImageUrl(),
                warehouse.getWarehouseName(), listing.getPrice(), offer.getDiscountPercentage(),
                pricing.discounted(listing.getPrice(), offer.getDiscountPercentage()),
                offer.getStartAt(), offer.getEndAt(), offer.isActive(), status, offer.getCreatedAt());
    }
}
