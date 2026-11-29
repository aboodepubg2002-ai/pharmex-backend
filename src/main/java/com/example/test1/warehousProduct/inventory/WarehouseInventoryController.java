package com.example.test1.warehousProduct.inventory;

import com.example.test1.warehousProduct.inventory.WarehouseInventoryDTO.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/warehouse/inventory")
@PreAuthorize("hasRole('WAREHOUSE')")
public class WarehouseInventoryController {
    private final WarehouseInventoryService service;

    public WarehouseInventoryController(WarehouseInventoryService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<ListingResponse> listings(Authentication authentication,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "ALL") String stock,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listings(authentication.getName(), search, categoryId, stock, page, size);
    }

    @GetMapping("/catalog")
    public PageResponse<CatalogProductResponse> catalog(Authentication authentication,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.catalog(authentication.getName(), search, categoryId, page, size);
    }

    @GetMapping("/categories")
    public CategoriesResponse categories(Authentication authentication) {
        return service.categories(authentication.getName());
    }

    @GetMapping("/summary")
    public SummaryResponse summary(Authentication authentication) {
        return service.summary(authentication.getName());
    }

    @PostMapping
    public ResponseEntity<ListingResponse> add(Authentication authentication, @RequestBody AddListingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.add(authentication.getName(), request));
    }

    @PatchMapping("/{listingId}")
    public ListingResponse update(Authentication authentication, @PathVariable UUID listingId,
            @RequestBody UpdateListingRequest request) {
        return service.update(authentication.getName(), listingId, request);
    }

    @PatchMapping("/{listingId}/archive")
    public ArchiveResponse archive(Authentication authentication, @PathVariable UUID listingId) {
        return service.archive(authentication.getName(), listingId);
    }
}
