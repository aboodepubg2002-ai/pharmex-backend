package com.example.test1.warehouse.home;


import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/warehouse/home")
public class WarehouseHomeController {
    private final WarehouseHomeService service;

    public WarehouseHomeController(WarehouseHomeService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<WarehouseHomeDTO.HomeResponse> getHome(Authentication authentication) {
        String email = authentication == null ? null : authentication.getName();
        return ResponseEntity.ok(service.getHome(email));
    }
}
