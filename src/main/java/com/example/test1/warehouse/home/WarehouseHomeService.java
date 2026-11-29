package com.example.test1.warehouse.home;

import com.example.test1.order.Order;
import com.example.test1.product.Product;
import com.example.test1.warehouse.Warehouse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class WarehouseHomeService {
    private final WarehouseHomeRepository repository;
    private final int lowStockThreshold;

    public WarehouseHomeService(
            WarehouseHomeRepository repository,
            @Value("${dawakom.warehouse.low-stock-threshold:10}") int lowStockThreshold
    ) {
        this.repository = repository;
        this.lowStockThreshold = Math.max(1, lowStockThreshold);
    }

    @Transactional(readOnly = true)
    public WarehouseHomeDTO.HomeResponse getHome(String authenticatedEmail) {
        if (authenticatedEmail == null || authenticatedEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        // Never trust warehouseId passed from a client; resolve from JWT identity.
        Warehouse warehouse = repository.findWarehouseForEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Warehouse account required"));
        UUID warehouseId = warehouse.getId();

        WarehouseHomeDTO.Summary summary = new WarehouseHomeDTO.Summary(
                repository.countListings(warehouseId),
                repository.countLowStock(warehouseId, lowStockThreshold),
                repository.countOutOfStock(warehouseId),
                repository.countOrderStatus(warehouseId, Order.Status.PENDING),
                repository.countOrdersInProgress(warehouseId)
        );

        List<WarehouseHomeDTO.RecentOrder> orders = repository.findRecentOrders(warehouseId)
                .stream()
                .map(o -> new WarehouseHomeDTO.RecentOrder(
                        o.getId(),
                        o.getPharmacy().getPharmacyName(),
                        o.getStatus().name(),
                        o.getCreatedAt(),
                        o.getTotalAmount(),
                        o.getItems().size()))
                .toList();

        List<WarehouseHomeDTO.ProductPreview> products = repository.findProductsPreview(warehouseId)
                .stream()
                .map(wp -> {
                    Product p = wp.getProduct();
                    return new WarehouseHomeDTO.ProductPreview(
                            wp.getId(), p.getId(), p.getNameAr(), p.getNameEn(),
                            p.getImageUrl(), wp.getPrice(), wp.getQuantity(), p.isActive());
                })
                .toList();

        String governorate = warehouse.getGovernorate() == null
                ? null : warehouse.getGovernorate().name();

        return new WarehouseHomeDTO.HomeResponse(
                new WarehouseHomeDTO.WarehouseSummary(
                        warehouseId, warehouse.getWarehouseName(), governorate),
                summary, lowStockThreshold, orders, products);
    }
}
