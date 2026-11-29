package com.example.test1.offer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Request and response records. Field names are JSON contract with Flutter. */
public final class OfferDTO {
    private OfferDTO() {}

    public record CreateOfferRequest(UUID warehouseProductId, BigDecimal discountPercentage,
                                     Instant startAt, Instant endAt) {}

    /** All fields optional; final merged interval is fully validated. */
    public record UpdateOfferRequest(BigDecimal discountPercentage, Instant startAt, Instant endAt) {}

    public record OfferResponse(
            UUID id, UUID warehouseProductId, UUID productId,
            String nameAr, String nameEn, String imageUrl, String warehouseName,
            BigDecimal originalPrice, BigDecimal discountPercentage, BigDecimal discountedPrice,
            Instant startAt, Instant endAt, boolean active, String status, Instant createdAt) {}

    public record OffersPage(List<OfferResponse> items, long total, int page, int size, boolean hasNext) {}
}
