package com.example.test1.order;

import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.notifications.NotificationService;
import com.example.test1.offer.OfferPricingService;
import com.example.test1.product.Product;
import com.example.test1.warehousProduct.WarehouseProduct;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

@Service
public class OrderService {
    
private final OrderRepository repository;
private final OfferPricingService pricing;
private final NotificationService notificationService;

public OrderService(
        OrderRepository repository,
        OfferPricingService pricing,
        NotificationService notificationService
) {
    this.repository = repository;
    this.pricing = pricing;
    this.notificationService = notificationService;
}


    @Transactional(readOnly = true)
    public List<OrderDTO.OrderResponse> recentOrders(String authenticatedEmail) {
        Pharmacy pharmacy = repository.findPharmacyByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Only a pharmacy can read orders"));
        return repository.findRecentPharmacyOrders(pharmacy.getId())
                .stream().map(this::toResponse).toList();
    }

    private OrderDTO.OrderResponse toResponse(Order order) {
        List<OrderDTO.OrderLineResponse> lines = order.getItems().stream()
                .map(i -> new OrderDTO.OrderLineResponse(
                        i.getWarehouseProduct().getId(), i.getNameArSnapshot(),
                        i.getNameEnSnapshot(), i.getQuantity(),
                        i.getUnitPrice(), i.getLineTotal()))
                .toList();
        return new OrderDTO.OrderResponse(
                order.getId(), order.getWarehouse().getId(),
                order.getWarehouse().getWarehouseName(), order.getStatus().name(),
                order.getCreatedAt(), order.getTotalAmount(), lines);
    }

    /**
     * Atomic checkout: all warehouses succeed, or all quantities/orders roll back.
     * Each distinct warehouse gets its own Order record.
     */
    @Transactional
    public OrderDTO.CheckoutResponse checkout(String authenticatedEmail, OrderDTO.CheckoutRequest request) {
        if (authenticatedEmail == null || authenticatedEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (request == null || request.items() == null || request.items().isEmpty()
                || request.items().size() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart must have 1 to 100 lines");
        }

        Pharmacy pharmacy = repository.findPharmacyByEmail(authenticatedEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Only a pharmacy account can place orders"));

        // Duplicate IDs are rejected. Sorting lock acquisition lowers the deadlock risk.
        Map<UUID, OrderDTO.CheckoutLine> requested = new TreeMap<>();
        for (OrderDTO.CheckoutLine line : request.items()) {
            if (line == null || line.warehouseProductId() == null || line.quantity() == null
                    || line.quantity() < 1 || line.quantity() > 99
                    || line.expectedUnitPrice() == null || line.expectedUnitPrice().signum() < 0
                    || line.expectedUnitPrice().scale() > 2) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cart line");
            }
            if (requested.putIfAbsent(line.warehouseProductId(), line) != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate warehouseProductId");
            }
        }

        Map<UUID, Order> ordersByWarehouse = new LinkedHashMap<>();
        for (Map.Entry<UUID, OrderDTO.CheckoutLine> entry : requested.entrySet()) {
            WarehouseProduct listing = repository.lockListing(entry.getKey())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.CONFLICT, "A product is no longer available"));

            Product product = listing.getProduct();
            int qty = entry.getValue().quantity();
            if (!product.isActive() || !listing.isActive() || listing.getQuantity() < qty) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Insufficient stock or an inactive product; refresh your cart");
            }

            BigDecimal price = listing.getPrice();
            if (price == null || price.signum() < 0 || price.scale() > 2) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Invalid current listing price");
            }
            // The listing row is locked: quote the CURRENT active offer in the same transaction.
            // The server never trusts a client-provided discount percentage or final price.
            price = pricing.quote(listing, Instant.now()).effectivePrice();
            if (price.compareTo(entry.getValue().expectedUnitPrice()) != 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Price has changed; refresh your cart before confirming");
            }

            UUID warehouseId = listing.getWareHouse().getId();
            Order order = ordersByWarehouse.computeIfAbsent(warehouseId, id -> {
                Order created = new Order();
                created.setPharmacy(pharmacy);
                created.setWarehouse(listing.getWareHouse());
                return created;
            });

            OrderItem item = new OrderItem();
            item.setWarehouseProduct(listing);
            item.setNameArSnapshot(product.getNameAr()==null||product.getNameAr().isBlank()?product.getNameEn():product.getNameAr());
            item.setNameEnSnapshot(product.getNameEn());
            item.setQuantity(qty);
            item.setUnitPrice(price);
            item.setLineTotal(price.multiply(BigDecimal.valueOf(qty)));
            order.addItem(item);

            // Reserve stock at checkout. Any failure rolls back EVERY decrement.
            listing.setQuantity(listing.getQuantity() - qty);
        }

        List<OrderDTO.OrderResponse> responses = new ArrayList<>();
        BigDecimal grandTotal = BigDecimal.ZERO.setScale(2);
        
for (Order order : ordersByWarehouse.values()) {

    repository.save(order);

    // Notify the warehouse about a new order
    notificationService.orderCreated(order);

    grandTotal = grandTotal.add(order.getTotalAmount());

    responses.add(toResponse(order));
}

        return new OrderDTO.CheckoutResponse(responses, grandTotal);
    }
}
