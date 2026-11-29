package com.example.test1.account.approval;

import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.pharmacy.PharmacyRepository;
import com.example.test1.security.auth.Roles;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehouse.WarehouseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class AccountApprovalService {
    private final UserAccountRepository users;
    private final PharmacyRepository pharmacies;
    private final WarehouseRepository warehouses;

    public AccountApprovalService(UserAccountRepository users,
                                  PharmacyRepository pharmacies,
                                  WarehouseRepository warehouses) {
        this.users = users;
        this.pharmacies = pharmacies;
        this.warehouses = warehouses;
    }

    @Transactional(readOnly = true)
    public AccountApprovalDTO.StatusResponse forAuthenticatedEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        UserAccount user = users.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found"));
        String facilityName;
        if (user.getRole() == Roles.PHARMACY) {
            Pharmacy p = pharmacies.findByUserAccount(user);
            facilityName = p == null ? "" : p.getPharmacyName();
        } else if (user.getRole() == Roles.WAREHOUSE) {
            Warehouse w = warehouses.findByUserAccount(user);
            facilityName = w == null ? "" : w.getWarehouseName();
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unsupported account type");
        }

        return new AccountApprovalDTO.StatusResponse(
                user.getRole().name(),
                user.getStatus() == null ? "PENDING" : user.getStatus().name(),
                user.isEmailVerified(),
                facilityName,
                Instant.now()
        );
    }
}
