package com.example.test1.pharmacy.home;

import com.example.test1.categories.Category;
import com.example.test1.offer.OfferPricingService;
import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.product.Product;
import com.example.test1.warehousProduct.WarehouseProduct;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.time.Instant;
import java.util.UUID;

@Service
public class PharmacyHomeService {
    private static final int PRODUCT_LIMIT = 50;
    private final PharmacyHomeRepository repository;
    private final OfferPricingService pricing;

    public PharmacyHomeService(PharmacyHomeRepository repository, OfferPricingService pricing) {
        this.repository = repository;
        this.pricing = pricing;
    }

    @Transactional(readOnly = true)
    public PharmacyHomeDTO.HomeResponse getHome(
            String authenticatedEmail, UUID categoryId, String search) {

        if (authenticatedEmail == null || authenticatedEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        Pharmacy pharmacy = repository.findPharmacyByAccountEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "No pharmacy profile is linked to this account"));

        var profile = new PharmacyHomeDTO.PharmacySummary(
                pharmacy.getId(),
                pharmacy.getPharmacyName(),
                pharmacy.getAddress(),
                pharmacy.getGovernorate() == null ? null : pharmacy.getGovernorate().name()
        );

        List<PharmacyHomeDTO.CategoryItem> categories = repository.findCategories()
                .stream().map(this::mapCategory).toList();

        // Results are warehouse listings. A product stocked by two warehouses appears twice.
        List<WarehouseProduct> listings = repository.findAvailableProducts(categoryId, search, PRODUCT_LIMIT);
        var quotes = pricing.quotes(listings, Instant.now());
        List<PharmacyHomeDTO.ProductItem> products = listings.stream()
                .map(wp -> mapWarehouseProduct(wp, quotes.get(wp.getId()))).toList();

        return new PharmacyHomeDTO.HomeResponse(profile, categories, products);
    }

    private PharmacyHomeDTO.CategoryItem mapCategory(Category category) {
        return new PharmacyHomeDTO.CategoryItem(
                category.getId(), category.getNameAr(),
                category.getNameEn(), category.getImageUrl());
    }

    private PharmacyHomeDTO.ProductItem mapWarehouseProduct(
            WarehouseProduct listing, OfferPricingService.Quote quote) {
        Product product = listing.getProduct();
        var warehouse = listing.getWareHouse();
        return new PharmacyHomeDTO.ProductItem(
                listing.getId(), product.getId(), warehouse.getId(),
                warehouse.getWarehouseName(), product.getCategory().getId(),
                (product.getNameAr()==null||product.getNameAr().isBlank()?product.getNameEn():product.getNameAr()), product.getNameEn(),
                product.getDescriptionAr(), product.getDescriptionEn(),
                product.getImageUrl(), quote.effectivePrice(), quote.originalPrice(),
                quote.discountPercentage(), quote.offerId(), quote.offerEndAt(), listing.getQuantity());
    }
}
