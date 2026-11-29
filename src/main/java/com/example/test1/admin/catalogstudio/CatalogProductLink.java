package com.example.test1.admin.catalogstudio;

import com.example.test1.product.Product;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Stable link: one catalog-studio entry maps to exactly one central Product. */
@Entity
@Table(name = "dawakom_catalog_product_link")
@Getter @Setter @NoArgsConstructor
public class CatalogProductLink {
    @Id
    @Column(name = "entry_id", length = 36, nullable = false, columnDefinition = "char(36)")
    private String entryId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, unique = true)
    private Product product;

    public CatalogProductLink(String entryId, Product product) {
        this.entryId = entryId;
        this.product = product;
    }
}
