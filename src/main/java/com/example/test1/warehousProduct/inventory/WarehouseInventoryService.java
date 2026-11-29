package com.example.test1.warehousProduct.inventory;

import com.example.test1.categories.Category;
import com.example.test1.product.Product;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehousProduct.WarehouseProduct;
import com.example.test1.warehousProduct.inventory.WarehouseInventoryDTO.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class WarehouseInventoryService {
    private static final int MAX_PAGE_SIZE = 30;
    private static final int LOW_STOCK_THRESHOLD = 10;
    private final WarehouseInventoryRepository repository;

    public WarehouseInventoryService(WarehouseInventoryRepository repository) {
        this.repository = repository;
    }

    private Warehouse currentWarehouse(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return repository.findWarehouseForEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Warehouse account required"));
    }

    private void validPage(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pagination");
        }
    }

    private String validSearch(String search) {
        if (search == null) return "";
        String trimmed = search.trim();
        if (trimmed.length() > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search too long");
        return trimmed;
    }

    @Transactional(readOnly = true)
    public PageResponse<ListingResponse> listings(String email, String search,
            UUID categoryId, String stock, int page, int size) {
        UUID warehouseId = currentWarehouse(email).getId();
        validPage(page, size);
        String normalizedStock = stock == null ? "ALL" : stock.trim().toUpperCase(Locale.ROOT);
        if (!List.of("ALL", "AVAILABLE", "LOW", "OUT").contains(normalizedStock)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown stock filter");
        }
        var result = repository.listings(warehouseId, validSearch(search), categoryId,
                normalizedStock, page, size);
        return new PageResponse<>(result.items().stream().map(this::toListing).toList(),
                result.total(), page, size, ((long) page + 1L) * size < result.total());
    }

    @Transactional(readOnly = true)
    public PageResponse<CatalogProductResponse> catalog(String email, String search,
            UUID categoryId, int page, int size) {
        UUID warehouseId = currentWarehouse(email).getId();
        validPage(page, size);
        var result = repository.catalog(warehouseId, validSearch(search), categoryId, page, size);
        return new PageResponse<>(result.items().stream().map(this::toCatalogProduct).toList(),
                result.total(), page, size, ((long) page + 1L) * size < result.total());
    }

    @Transactional(readOnly = true)
    public CategoriesResponse categories(String email) {
        currentWarehouse(email);
        return new CategoriesResponse(repository.categories().stream()
                .map(c -> new CategoryResponse(c.getId(), c.getNameAr(), c.getNameEn(), c.getImageUrl()))
                .toList());
    }

    @Transactional(readOnly = true)
    public SummaryResponse summary(String email) {
        UUID warehouseId = currentWarehouse(email).getId();
        long total = repository.count(warehouseId, "");
        long available = repository.count(warehouseId, "and wp.quantity > 0");
        long low = repository.count(warehouseId, "and wp.quantity between 1 and 10");
        long out = repository.count(warehouseId, "and wp.quantity = 0");
        return new SummaryResponse(total, available, low, out, LOW_STOCK_THRESHOLD);
    }

    @Transactional
    public ListingResponse add(String email, AddListingRequest request) {
        UUID warehouseId = currentWarehouse(email).getId();
        if (request == null || request.productId() == null || request.quantity() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product, price and quantity required");
        }
        BigDecimal price = validatePrice(request.price());
        int quantity = validateQuantity(request.quantity());
        // Protect against two simultaneous adds for one warehouse through this service.
        Warehouse warehouse = repository.lockWarehouse(warehouseId);
        if (warehouse == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Warehouse not found");
        Product product = repository.findProduct(request.productId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Catalog product not found"));
        if (!product.isActive()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Catalog product is inactive");
        if (repository.isSellerManagedProduct(product.getId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This product belongs to a warehouse listing. Create your own product instead");

        var existing = repository.findListingsByWarehouseAndProduct(warehouseId, product.getId());
        if (existing.size() > 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Duplicate listings exist for this catalog product; ask an administrator to reconcile them");
        }
        WarehouseProduct listing;
        if (!existing.isEmpty()) {
            listing = repository.lockListing(existing.get(0).getId());
            if (listing.isAdminBlocked())
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Listing blocked by administration");
            if (listing.isActive()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Product already in inventory");
            listing.setActive(true); // reactivation preserves historical order FK
        } else {
            listing = new WarehouseProduct();
            listing.setWareHouse(warehouse);
            listing.setProduct(product);
            listing.setActive(true);
            repository.persist(listing);
        }
        listing.setPrice(price);
        listing.setQuantity(quantity);
        return toListing(listing);
    }

    @Transactional
    public ListingResponse update(String email, UUID listingId, UpdateListingRequest request) {
        UUID warehouseId = currentWarehouse(email).getId();
        if (request == null || (request.price() == null && request.quantity() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nothing to update");
        }
        WarehouseProduct listing = repository.lockListing(listingId);
        if (listing == null || !listing.getWareHouse().getId().equals(warehouseId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found");
        }
        if (listing.isAdminBlocked())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Listing blocked by administration");
        if (!listing.isActive()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Listing is archived");
        if (request.price() != null) listing.setPrice(validatePrice(request.price()));
        if (request.quantity() != null) listing.setQuantity(validateQuantity(request.quantity()));
        return toListing(listing);
    }

    @Transactional
    public ArchiveResponse archive(String email, UUID listingId) {
        UUID warehouseId = currentWarehouse(email).getId();
        WarehouseProduct listing = repository.lockListing(listingId);
        if (listing == null || !listing.getWareHouse().getId().equals(warehouseId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found");
        }
        // Soft-archive: existing OrderItem.warehouseProduct references remain valid.
        listing.setActive(false);
        return new ArchiveResponse(listing.getId(), listing.isActive());
    }

    private BigDecimal validatePrice(BigDecimal price) {
        if (price == null || price.signum() <= 0 || price.scale() > 2 || price.precision() - price.scale() > 13) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Price must be positive with at most 2 decimals");
        }
        return price.setScale(2);
    }

    private int validateQuantity(Integer quantity) {
        if (quantity == null || quantity < 0 || quantity > 1_000_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid available quantity");
        }
        return quantity;
    }

    private ListingResponse toListing(WarehouseProduct listing) {
        Product p = listing.getProduct();
        Category c = p.getCategory();
        return new ListingResponse(listing.getId(), p.getId(), c.getId(), c.getNameAr(), c.getNameEn(),
                (p.getNameAr()==null||p.getNameAr().isBlank()?p.getNameEn():p.getNameAr()), p.getNameEn(), p.getDescriptionAr(), p.getDescriptionEn(), p.getImageUrl(),
                listing.getPrice(), listing.getQuantity(), listing.isActive());
    }

    private CatalogProductResponse toCatalogProduct(Product p) {
        Category c = p.getCategory();
        return new CatalogProductResponse(p.getId(), c.getId(), c.getNameAr(), c.getNameEn(),
                (p.getNameAr()==null||p.getNameAr().isBlank()?p.getNameEn():p.getNameAr()), p.getNameEn(), p.getDescriptionAr(), p.getDescriptionEn(), p.getImageUrl());
    }
}
