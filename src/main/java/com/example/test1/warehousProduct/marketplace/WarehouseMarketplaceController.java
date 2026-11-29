package com.example.test1.warehousProduct.marketplace;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

@RestController
@RequestMapping("/api/warehouse/marketplace")
@PreAuthorize("hasRole('WAREHOUSE')")
public class WarehouseMarketplaceController {
    private final WarehouseMarketplaceService service;
    public WarehouseMarketplaceController(WarehouseMarketplaceService service){this.service=service;}

    @GetMapping("/items")
    public WarehouseMarketplaceService.MyPage list(Authentication a,
        @RequestParam(defaultValue="") String search,
        @RequestParam(defaultValue="0") int page,
        @RequestParam(defaultValue="20") int size){return service.mine(a.getName(),search,page,size);}

    @PostMapping("/items")
    public ResponseEntity<WarehouseMarketplaceService.ItemView> add(Authentication a,
            @RequestBody WarehouseMarketplaceService.ItemRequest r){
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(a.getName(),r));
    }
    @PatchMapping("/items/{listingId}")
    public WarehouseMarketplaceService.ItemView edit(Authentication a,@PathVariable UUID listingId,
            @RequestBody WarehouseMarketplaceService.UpdateRequest r){
        return service.update(a.getName(),listingId,r);
    }
    @PatchMapping("/items/{listingId}/availability")
    public WarehouseMarketplaceService.ItemView availability(Authentication a,
            @PathVariable UUID listingId,@RequestParam boolean active){
        return service.availability(a.getName(),listingId,active);
    }
    @PostMapping(value="/imports/preview",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public WarehouseMarketplaceService.ImportPreview preview(Authentication a,
            @RequestPart("file") MultipartFile file){return service.preview(a.getName(),file);}
    @PostMapping(value="/imports/commit",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public WarehouseMarketplaceService.ImportResult commit(Authentication a,
            @RequestPart("file") MultipartFile file,@RequestParam boolean confirm,
            @RequestParam(required=false) UUID categoryId){
        return service.importFile(a.getName(),file,confirm,categoryId);
    }
}
