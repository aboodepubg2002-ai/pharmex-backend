package com.example.test1.admin.marketplace;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/marketplace")
@PreAuthorize("hasRole('ADMIN')")
public class AdminMarketplaceController {
    private final AdminMarketplaceService service;
    public AdminMarketplaceController(AdminMarketplaceService service){this.service=service;}
    @GetMapping("/summary") public AdminMarketplaceService.Stats summary(){return service.stats();}
    @GetMapping("/listings") public AdminMarketplaceService.Page listings(
            @RequestParam(defaultValue="") String q,
            @RequestParam(defaultValue="ALL") String status,
            @RequestParam(required=false) UUID warehouseId,
            @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size){
        return service.list(q,status,warehouseId,page,size);
    }
    @PatchMapping("/listings/{listingId}/moderation")
    public AdminMarketplaceService.Listing moderation(Authentication a,@PathVariable UUID listingId,
            @RequestBody AdminMarketplaceService.Decision decision){
        return service.decide(listingId,a.getName(),decision);
    }
}
