package com.example.test1.pharmacy.itemdetails;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Read-only DTO for a specific warehouse listing. */
public final class ItemDetailsDTO {
    private ItemDetailsDTO() {}

    public record ItemDetailsResponse(
            UUID warehouseProductId,
            UUID productId,
            UUID warehouseId,
            UUID categoryId,
            String categoryNameAr,
            String categoryNameEn,
            String warehouseName,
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
}
