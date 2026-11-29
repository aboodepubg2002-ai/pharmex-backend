package com.example.test1.warehousProduct.imports;

import com.example.test1.warehousProduct.imports.WarehouseImportDTO.*;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/warehouse/imports")
@PreAuthorize("hasRole('WAREHOUSE')")
public class WarehouseImportController {
    private final WarehouseImportService service;
    public WarehouseImportController(WarehouseImportService service) { this.service = service; }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BatchResponse upload(Authentication auth, @RequestPart("file") MultipartFile file) {
        return service.upload(auth.getName(), file);
    }

    @GetMapping("/catalog")
    public CatalogResponse catalog(Authentication auth,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page) {
        return service.searchCatalog(auth.getName(), search, page);
    }

    @GetMapping("/recent")
    public RecentResponse recent(Authentication auth) { return service.recent(auth.getName()); }

    @GetMapping("/{batchId}")
    public BatchResponse get(Authentication auth, @PathVariable UUID batchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        return service.get(auth.getName(), batchId, page, size);
    }

    @PatchMapping("/{batchId}/mapping")
    public BatchResponse mapping(Authentication auth, @PathVariable UUID batchId,
            @RequestBody MappingRequest request) {
        return service.mapping(auth.getName(), batchId, request);
    }

    @PatchMapping("/{batchId}/rows/{rowIndex}")
    public BatchResponse correction(Authentication auth, @PathVariable UUID batchId,
            @PathVariable int rowIndex, @RequestBody RowCorrection request) {
        return service.correct(auth.getName(), batchId, rowIndex, request);
    }

    @PostMapping("/{batchId}/commit")
    public CommitResponse commit(Authentication auth, @PathVariable UUID batchId,
            @RequestBody CommitRequest request) {
        return service.commit(auth.getName(), batchId, request);
    }
}
