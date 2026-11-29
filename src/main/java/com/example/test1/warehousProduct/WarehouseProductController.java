package com.example.test1.warehousProduct;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Legacy read endpoint retained temporarily for older clients.
 * POST /api/warehousesproducts is deliberately removed and denied in SecurityConfig.
 * Inventory writes: /api/warehouse/inventory.
 */
@Deprecated
@RestController
@RequestMapping("/api/warehousesproducts")
@PreAuthorize("hasAnyRole('PHARMACY', 'WAREHOUSE', 'ADMIN')")
public class WarehouseProductController {
    private final WarehouseProductService warehouseProductService;

    public WarehouseProductController(WarehouseProductService warehouseProductService) {
        this.warehouseProductService = warehouseProductService;
    }

    @GetMapping("/warehouseid/{id}")
    public ResponseEntity<List<WarehouseProductDTO.WarehouseProductResponse>>
    getOneWarehouseProductFromWarehouseId(@PathVariable("id") UUID warehouseId) {
        return ResponseEntity.ok(
                warehouseProductService.getOneWarehouseProductFromWarehouseId(warehouseId));
    }
}
