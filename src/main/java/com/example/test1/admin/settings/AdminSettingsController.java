package com.example.test1.admin.settings;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/settings")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSettingsController {
    private final AdminSettingsService service;
    public AdminSettingsController(AdminSettingsService service){this.service=service;}
    @GetMapping public Map<String,String> all(){return service.read();}
    @PutMapping public Map<String,String> save(Authentication a,@RequestBody Map<String,String> body){
        return service.save(a,body);
    }
}
