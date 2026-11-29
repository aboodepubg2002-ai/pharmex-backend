package com.example.test1.warehousProduct.imports;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** All API request/response records for warehouse file imports. */
public final class WarehouseImportDTO {
    private WarehouseImportDTO() {}

    /** Zero-based column positions; null means that column is not supplied. */
    public record Mapping(Integer productId, Integer name, Integer barcode,
                          Integer price, Integer quantity) {}

    public record MappingRequest(Mapping mapping, String quantityMode, UUID defaultCategoryId, Boolean createMissing) {}

    /** Null keeps a previous override; blank productId clears a manual match. */
    public record RowCorrection(String productId, String price, Integer quantity,
                                Boolean ignored, String name) {}

    public record Suggestion(UUID productId, String nameAr, String nameEn, int score) {}

    public record RowResponse(int rowIndex, int sourceLine, String sourceName, String barcode,
                              String rawPrice, String rawQuantity, String matchedProductId,
                              String matchedName, String status, String issueCode,
                              String message, BigDecimal price, Integer quantity,
                              boolean ignored, List<Suggestion> suggestions) {}

    public record BatchResponse(UUID batchId, String fileName, String status, Instant createdAt,
                                List<String> headers, Mapping mapping, String quantityMode,
                                UUID defaultCategoryId, boolean createMissing,
                                int totalRows, int matchedRows, int newRows, int reviewRows, int errorRows,
                                int ignoredRows, int page, int size, boolean hasNext,
                                List<RowResponse> rows) {}

    public record CatalogResponse(List<Suggestion> items, boolean hasNext) {}

    public record BatchSummary(UUID batchId, String fileName, String status, Instant createdAt) {}
    public record RecentResponse(List<BatchSummary> items) {}

    public record CommitRequest(boolean confirm) {}
    public record CommitResponse(UUID batchId, int created, int updated,
                                 int reactivated, int ignored, Instant committedAt) {}
}
