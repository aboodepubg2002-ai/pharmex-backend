package com.example.test1.product;

import com.example.test1.categories.Category;
import com.example.test1.manufacturer.Manufacturer;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "product")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class Product {
    @Id @GeneratedValue(generator = "UUID") @UuidGenerator
    private UUID id;

    // Ministry records have a Latin commercial name, with no verified Arabic translation.
    @Column(name = "name_ar", length = 255)
    private String nameAr;

    @Column(name = "name_en", nullable = false, length = 255)
    private String nameEn;

    @Column(name = "desc_ar", length = 255)
    private String descriptionAr;

    @Column(name = "desc_en", length = 255)
    private String descriptionEn;

    @Column(name = "image_url", length = 255)
    private String imageUrl;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    // Keep Category REQUIRED for compatibility with existing warehouse inventory/home UI.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manufacturer_id")
    private Manufacturer manufacturer;

    @Column(name = "composition", columnDefinition = "TEXT")
    private String composition;

    @Column(name = "strength", length = 255)
    private String strength;

    @Column(name = "dosage_form", length = 255)
    private String dosageForm;

    @Column(name = "package_description", length = 512)
    private String packageDescription;

    @PrePersist
    public void ensureCreatedAt() {
        if (createdAt == null) createdAt = Instant.now();
    }
}
