package com.example.test1.admin.access;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/access")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAccessController {
    private final AdminAccessService service;
    public AdminAccessController(AdminAccessService service) { this.service=service; }
    @GetMapping public AdminAccessService.GrantsView view(Authentication a) { return service.list(a); }
    public record ChangeRequest(String email,String operation,boolean enabled) {}
    @PatchMapping("/grants")
    public AdminAccessService.GrantsView change(Authentication a,@RequestBody ChangeRequest r) {
        service.change(a,r.email(),r.operation(),r.enabled());
        return service.list(a);
    }
}
