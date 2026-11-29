package com.example.test1.pharmacy.itemdetails;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/pharmacy/warehouse-products")
public class ItemDetailsController {
    private final ItemDetailsService service;

    public ItemDetailsController(ItemDetailsService service) {
        this.service = service;
    }

    @GetMapping("/{warehouseProductId}")
    public ItemDetailsDTO.ItemDetailsResponse getDetails(
            @PathVariable UUID warehouseProductId) {
        return service.getDetails(warehouseProductId);
    }
}
