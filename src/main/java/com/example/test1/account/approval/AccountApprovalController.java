package com.example.test1.account.approval;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account")
public class AccountApprovalController {
    private final AccountApprovalService service;

    public AccountApprovalController(AccountApprovalService service) {
        this.service = service;
    }

    /** Only the authenticated user's status; no user ID or email parameter. */
    @GetMapping("/approval-status")
    @PreAuthorize("hasAnyRole('PHARMACY', 'WAREHOUSE')")
    public AccountApprovalDTO.StatusResponse status(Authentication authentication) {
        return service.forAuthenticatedEmail(authentication == null ? null : authentication.getName());
    }
}
