package com.example.test1.admin.warehouseapproval;

import com.example.test1.security.auth.Roles;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.VerificationStatus;
import com.example.test1.warehouse.Warehouse;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class WarehouseApprovalService {
    private final WarehouseApprovalRepository warehouses;
    private final WarehouseApprovalAccountRepository accounts;
    private final WarehouseApprovalAuditRepository audits;

    public WarehouseApprovalService(WarehouseApprovalRepository warehouses,
                                    WarehouseApprovalAccountRepository accounts,
                                    WarehouseApprovalAuditRepository audits) {
        this.warehouses = warehouses;
        this.accounts = accounts;
        this.audits = audits;
    }

    @Transactional(readOnly = true)
    public WarehouseApprovalDTO.PageResult pending(int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pagination");
        }
        var result = warehouses.findByAccountStatus(VerificationStatus.PENDING,
                PageRequest.of(page, size));
        var items = result.getContent().stream().map(this::toSummary).toList();
        return new WarehouseApprovalDTO.PageResult(items, page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public WarehouseApprovalDTO.WarehouseSummary decide(UUID id, String adminEmail,
                                                        WarehouseApprovalDTO.Decision request) {
        if (request == null || request.status() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status is required");
        }
        String target = request.status().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED", "SUSPENDED", "PENDING").contains(target)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.length() > 500 ||
                (Set.of("REJECTED", "SUSPENDED").contains(target) && reason.length() < 10)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Rejection/suspension requires 10-500 character reason");
        }

        Warehouse warehouse = warehouses.lockWarehouse(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        UserAccount user = accounts.lockAccount(warehouse.getUserAccount().getId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        UserAccount admin = accounts.findByEmail(adminEmail).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin not found"));
        if (admin.getRole() != Roles.ADMIN || user.getRole() != Roles.WAREHOUSE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid roles");
        }
        String previous = user.getStatus() == null ? "PENDING" : user.getStatus().name();
        if (previous.equals(target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Status unchanged");
        }
        boolean transitionAllowed = switch (target) {
            case "APPROVED" -> Set.of("PENDING", "REJECTED", "SUSPENDED").contains(previous);
            case "REJECTED" -> previous.equals("PENDING");
            case "SUSPENDED" -> previous.equals("APPROVED");
            case "PENDING" -> Set.of("REJECTED", "SUSPENDED").contains(previous);
            default -> false;
        };
        if (!transitionAllowed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid status transition");
        }
        if (target.equals("APPROVED")) {
            if (!user.isEmailVerified() || isBlank(warehouse.getLicenseNumber()) ||
                    isBlank(warehouse.getProfessionalLicenseImageUrl()) ||
                    isBlank(warehouse.getIdCardFrontImageUrl()) ||
                    isBlank(warehouse.getIdCardBackImageUrl())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Email or licensing evidence not complete");
            }
            // Presence of an uploaded document is not proof that it is legitimate.
            if (reason.isBlank()) reason = "License and identity documents manually reviewed";
        }
        user.setStatus(VerificationStatus.valueOf(target));
        accounts.save(user);
        audits.save(new WarehouseApprovalAudit(id, admin.getId(), adminEmail,
                previous, target, reason));
        return toSummary(warehouse);
    }

    private boolean isBlank(String text) { return text == null || text.isBlank(); }

    private WarehouseApprovalDTO.WarehouseSummary toSummary(Warehouse w) {
        UserAccount u = w.getUserAccount();
        return new WarehouseApprovalDTO.WarehouseSummary(w.getId(), w.getWarehouseName(),
                u.getEmail(), w.getLicenseNumber(), u.isEmailVerified(),
                u.getStatus() == null ? "PENDING" : u.getStatus().name(),
                w.getProfessionalLicenseImageUrl());
    }
}
