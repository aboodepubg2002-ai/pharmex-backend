package com.example.test1.warehousProduct.inventory;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Public API contract. Prices and stock are NEVER accepted from a client during checkout. */
public final class WarehouseInventoryDTO {
    private WarehouseInventoryDTO() {}

    public record ListingResponse(
            UUID listingId, UUID productId, UUID categoryId,
            String categoryNameAr, String categoryNameEn,
            String nameAr, String nameEn,
            String descriptionAr, String descriptionEn, String imageUrl,
            BigDecimal price, int quantity, boolean active) {}

    public record CatalogProductResponse(
            UUID productId, UUID categoryId,
            String categoryNameAr, String categoryNameEn,
            String nameAr, String nameEn,
            String descriptionAr, String descriptionEn, String imageUrl) {}

    public record CategoryResponse(UUID id, String nameAr, String nameEn, String imageUrl) {}

    public record PageResponse<T>(List<T> items, long total, int page, int size, boolean hasNext) {}
    public record CategoriesResponse(List<CategoryResponse> items) {}

    public record SummaryResponse(long total, long available, long lowStock, long outOfStock, int lowStockThreshold) {}

    public record AddListingRequest(UUID productId, BigDecimal price, Integer quantity) {}
    public record UpdateListingRequest(BigDecimal price, Integer quantity) {}
    public record ArchiveResponse(UUID listingId, boolean active) {}
}
