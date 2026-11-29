package com.example.test1.offer;

import com.example.test1.offer.OfferDTO.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/warehouse/offers")
@PreAuthorize("hasRole('WAREHOUSE')")
public class OfferController {
    private final OfferService service;

    public OfferController(OfferService service) { this.service = service; }

    @GetMapping
    public OffersPage list(Authentication authentication,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(authentication.getName(), status, search, page, size);
    }

    @PostMapping
    public ResponseEntity<OfferResponse> create(Authentication authentication,
                                                 @RequestBody CreateOfferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(authentication.getName(), request));
    }

    @PatchMapping("/{id}")
    public OfferResponse update(Authentication authentication, @PathVariable UUID id,
                                @RequestBody UpdateOfferRequest request) {
        return service.update(authentication.getName(), id, request);
    }

    @PatchMapping("/{id}/deactivate")
    public OfferResponse deactivate(Authentication authentication, @PathVariable UUID id) {
        return service.deactivate(authentication.getName(), id);
    }
}
