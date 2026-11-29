package com.example.test1.admin.pharmacies;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/pharmacies")
@PreAuthorize("hasRole('ADMIN')")
public class AdminPharmacyController {
    private final AdminPharmacyService service;
    public AdminPharmacyController(AdminPharmacyService service) {
        this.service = service;
    }

    @GetMapping
    public AdminPharmacyDTO.PageResult list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return service.list(q, status, page, size);
    }

    @GetMapping("/stats")
    public AdminPharmacyDTO.Stats stats() { return service.stats(); }

    @GetMapping("/{id}")
    public AdminPharmacyDTO.Details details(@PathVariable UUID id) {
        return service.details(id);
    }

    @PatchMapping("/{id}/status")
    public AdminPharmacyDTO.Details changeStatus(
            @PathVariable UUID id, @RequestBody AdminPharmacyDTO.ChangeStatusRequest body,
            Authentication authentication) {
        return service.changeStatus(id, authentication.getName(), body);
    }
}
