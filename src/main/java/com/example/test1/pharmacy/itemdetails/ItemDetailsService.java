package com.example.test1.pharmacy.itemdetails;

import com.example.test1.product.Product;
import com.example.test1.offer.OfferPricingService;
import com.example.test1.warehousProduct.WarehouseProduct;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;
import java.time.Instant;

@Service
public class ItemDetailsService {
    private final ItemDetailsRepository repository;
    private final OfferPricingService pricing;

    public ItemDetailsService(ItemDetailsRepository repository, OfferPricingService pricing) {
        this.repository = repository;
        this.pricing = pricing;
    }

    @Transactional(readOnly = true)
    public ItemDetailsDTO.ItemDetailsResponse getDetails(UUID warehouseProductId) {
        WarehouseProduct listing = repository.findActiveListingById(warehouseProductId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Warehouse product not found"));

        Product product = listing.getProduct();
        var category = product.getCategory();
        var warehouse = listing.getWareHouse();
        var quote = pricing.quote(listing, Instant.now());

        return new ItemDetailsDTO.ItemDetailsResponse(
                listing.getId(),
                product.getId(),
                warehouse.getId(),
                category.getId(),
                category.getNameAr(),
                category.getNameEn(),
                warehouse.getWarehouseName(),
                (product.getNameAr()==null||product.getNameAr().isBlank()?product.getNameEn():product.getNameAr()),
                product.getNameEn(),
                product.getDescriptionAr(),
                product.getDescriptionEn(),
                product.getImageUrl(),
                quote.effectivePrice(),
                quote.originalPrice(),
                quote.discountPercentage(),
                quote.offerId(),
                quote.offerEndAt(),
                listing.getQuantity()
        );
    }
}
