package com.example.test1.admin.warehouseapproval;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/warehouse-approvals")
@PreAuthorize("hasRole('ADMIN')")
public class WarehouseApprovalController {
    private final WarehouseApprovalService service;

    public WarehouseApprovalController(WarehouseApprovalService service) {
        this.service = service;
    }

    @GetMapping("/pending")
    public WarehouseApprovalDTO.PageResult pending(@RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return service.pending(page, size);
    }

    @PatchMapping("/{warehouseId}")
    public WarehouseApprovalDTO.WarehouseSummary decide(@PathVariable UUID warehouseId,
            @RequestBody WarehouseApprovalDTO.Decision request, Authentication auth) {
        return service.decide(warehouseId, auth.getName(), request);
    }
}
