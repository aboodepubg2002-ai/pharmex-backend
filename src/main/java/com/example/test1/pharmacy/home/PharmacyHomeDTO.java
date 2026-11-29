package com.example.test1.pharmacy.home;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read-only response objects for the pharmacy home screen. */
public final class PharmacyHomeDTO {
    private PharmacyHomeDTO() {}

    public record PharmacySummary(
            UUID id,
            String pharmacyName,
            String address,
            String governorate
    ) {}

    public record CategoryItem(
            UUID id,
            String nameAr,
            String nameEn,
            String imageUrl
    ) {}

    // Each row is one warehouse's listing, not one unique catalog Product.
    public record ProductItem(
            UUID warehouseProductId,
            UUID productId,
            UUID warehouseId,
            String warehouseName,
            UUID categoryId,
            String nameAr,
            String nameEn,
            String descriptionAr,
            String descriptionEn,
            String imageUrl,
            BigDecimal price,
            BigDecimal originalPrice,
            BigDecimal discountPercentage,
            UUID activeOfferId,
            Instant offerEndAt,
            int availableQuantity
    ) {}

    public record HomeResponse(
            PharmacySummary pharmacy,
            List<CategoryItem> categories,
            List<ProductItem> products
    ) {}
}
