package com.example.test1.warehousProduct;

import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehouse.WarehouseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * Backward-compatible READ service. Old createOneWarehouseProduct() was
 * intentionally removed because clients could forge wareHouseId.
 * Use WarehouseInventoryService.add/update/archive for all writes.
 */
@Service
public class WarehouseProductService {
    private final WarehouseProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;

    public WarehouseProductService(WarehouseProductRepository productRepository,
                                   WarehouseRepository warehouseRepository) {
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
    }

    @Deprecated
    @PreAuthorize("hasAnyRole('PHARMACY', 'WAREHOUSE', 'ADMIN')")
    @Transactional(readOnly = true)
    public WarehouseProductDTO.WarehouseProductResponse getOneWarehouseProduct(UUID id) {
        WarehouseProduct listing = productRepository.findVisibleById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not available"));
        assertCanReadWarehouse(listing.getWareHouse());
        return toResponse(listing);
    }

    @Deprecated
    @PreAuthorize("hasAnyRole('PHARMACY', 'WAREHOUSE', 'ADMIN')")
    @Transactional(readOnly = true)
    public List<WarehouseProductDTO.WarehouseProductResponse>
    getOneWarehouseProductFromWarehouseId(UUID warehouseId) {
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        assertCanReadWarehouse(warehouse);
        return productRepository.findByWareHouse(warehouse).stream()
                .map(this::toResponse).toList();
    }

    private void assertCanReadWarehouse(Warehouse warehouse) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        boolean isPharmacy = hasRole(authentication, "ROLE_PHARMACY");
        boolean isAdmin = hasRole(authentication, "ROLE_ADMIN");
        if (isPharmacy || isAdmin) return; // Public catalog pricing for authenticated pharmacies.
        boolean isWarehouse = hasRole(authentication, "ROLE_WAREHOUSE");
        if (isWarehouse && warehouse.getUserAccount() != null &&
                warehouse.getUserAccount().getEmail().equalsIgnoreCase(authentication.getName())) return;
        // Do not reveal whether another warehouse exists.
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Warehouse not found");
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(role::equals);
    }

    private WarehouseProductDTO.WarehouseProductResponse toResponse(WarehouseProduct listing) {
        return WarehouseProductDTO.WarehouseProductResponse.builder()
                .id(listing.getId())
                .price(listing.getPrice())
                .quantity(listing.getQuantity())
                .wareHouseId(listing.getWareHouse().getId())
                .productId(listing.getProduct().getId())
                .build();
    }
}
