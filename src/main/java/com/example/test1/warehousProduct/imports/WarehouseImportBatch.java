package com.example.test1.warehousProduct.imports;

import com.example.test1.warehouse.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/** Server-side staging; inventory remains unchanged until an explicit commit. */
@Entity
@Table(name = "warehouse_import_batches", indexes = {
        @Index(name = "idx_import_warehouse_created", columnList = "warehouse_id,created_at")
})
@Getter @Setter
public class WarehouseImportBatch {
    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(nullable = false, length = 20)
    private String status = "DRAFT";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "committed_at")
    private Instant committedAt;

    @Lob
    @Column(name = "stage_json", columnDefinition = "LONGTEXT", nullable = false)
    private String stageJson;
}
