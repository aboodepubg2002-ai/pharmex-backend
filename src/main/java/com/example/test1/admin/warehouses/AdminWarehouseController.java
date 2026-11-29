package com.example.test1.admin.warehouses;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/warehouses")
@PreAuthorize("hasRole('ADMIN')")
public class AdminWarehouseController {
    private final AdminWarehouseService service;

    public AdminWarehouseController(AdminWarehouseService service) {
        this.service = service;
    }

    @GetMapping
    public AdminWarehouseDTO.PageResult list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return service.list(q, status, page, size);
    }

    @GetMapping("/stats")
    public AdminWarehouseDTO.Stats stats() {
        return service.stats();
    }

    @GetMapping("/{id}")
    public AdminWarehouseDTO.Details details(@PathVariable UUID id) {
        return service.details(id);
    }

    @PatchMapping("/{id}/status")
    public AdminWarehouseDTO.Details changeStatus(
            @PathVariable UUID id,
            @RequestBody AdminWarehouseDTO.ChangeStatusRequest body,
            Authentication authentication) {
        return service.changeStatus(id, authentication.getName(), body);
    }
}
