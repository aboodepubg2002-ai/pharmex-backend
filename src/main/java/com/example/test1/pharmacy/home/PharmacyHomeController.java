package com.example.test1.pharmacy.home;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/pharmacy")
public class PharmacyHomeController {
    private final PharmacyHomeService service;

    public PharmacyHomeController(PharmacyHomeService service) {
        this.service = service;
    }

    @GetMapping("/home")
    public PharmacyHomeDTO.HomeResponse getHome(
            Authentication authentication,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String search) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return service.getHome(authentication.getName(), categoryId, search);
    }
}
