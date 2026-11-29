package com.example.test1.admin.catalog;

import java.util.List;

public final class AdminCatalogueDTO {
    private AdminCatalogueDTO() {}

    public record Preview(
        int total, int ready, int needsReview, int duplicateRows,
        int unspecifiedStrength, int volumeConflicts, int manufacturers, String checkedOn,
        List<String> warnings
    ) {}

    public record ImportResult(
        int imported, int ready, int needsReview, String checkedOn,
        String message
    ) {}

    public record Summary(long total, long ready, long needsReview, long published,
                          long manufacturers) {}

    public record PublishResult(int published, long remainingReady, String message) {}

    public record Issue(
        String sourceProductId, String name, String companyAsPublished,
        String strengthAsPublished, String packAsPublished, String reviewStatus
    ) {}
}
