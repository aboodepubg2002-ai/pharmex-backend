package com.example.test1.admin.catalog;

import com.example.test1.product.Product;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name="official_catalog_record", indexes={
    @Index(name="idx_moh_review_status", columnList="review_status"),
    @Index(name="idx_moh_company", columnList="company_as_published")
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class OfficialCatalogRecord {
    // Ministry row identifier, NOT a marketing authorization number.
    @Id @Column(name="source_product_id", length=64)
    private String sourceProductId;

    @Column(name="record_id", nullable=false, length=100)
    private String recordId;

    @Column(name="name", nullable=false, length=255)
    private String name;

    @Column(name="company_as_published", nullable=false, length=255)
    private String companyAsPublished;

    @Column(name="company_ar", length=255)
    private String companyAr;

    @Column(name="ingredient_as_published", columnDefinition="TEXT")
    private String ingredientAsPublished;

    @Column(name="strength_as_published", length=255)
    private String strengthAsPublished;

    @Column(name="form_as_published", length=255)
    private String formAsPublished;

    @Column(name="pack_as_published", length=512)
    private String packAsPublished;

    @Column(name="content_hash", nullable=false, length=64)
    private String contentHash;

    @Column(name="review_status", nullable=false, length=32)
    private String reviewStatus; // READY, REVIEW_REQUIRED, PUBLISHED

    @Column(name="checked_on", nullable=false, length=10)
    private String checkedOn;

    @Column(name="updated_at", nullable=false)
    private Instant updatedAt;

    @ManyToOne(fetch=FetchType.LAZY)
    @JoinColumn(name="product_id")
    private Product product;
}
