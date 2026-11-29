package com.example.test1.profile;

import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.pharmacy.PharmacyRepository;
import com.example.test1.security.auth.Roles;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;
import com.example.test1.warehouse.Warehouse;
import com.example.test1.warehouse.WarehouseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;

@Service
public class ProfileService {
    private final UserAccountRepository users;
    private final PharmacyRepository pharmacies;
    private final WarehouseRepository warehouses;
    private final PasswordEncoder passwordEncoder;

    public ProfileService(UserAccountRepository users,
                          PharmacyRepository pharmacies,
                          WarehouseRepository warehouses,
                          PasswordEncoder passwordEncoder) {
        this.users = users;
        this.pharmacies = pharmacies;
        this.warehouses = warehouses;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public ProfileDTO.Response getProfile(String authenticatedEmail) {
        UserAccount account = requireAccount(authenticatedEmail);
        return toResponse(account);
    }

    @Transactional
    public ProfileDTO.Response updateProfile(String authenticatedEmail,
                                             ProfileDTO.UpdateRequest request) {
        UserAccount account = requireAccount(authenticatedEmail);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing request body");
        }

        String phone = request.phone() == null ? null : validatePhone(request.phone());
        String address = request.address() == null ? null : validateAddress(request.address());

        if (account.getRole() == Roles.PHARMACY) {
            Pharmacy pharmacy = requirePharmacy(account);
            if (phone != null) pharmacy.getPharmaceutical().setPhone(phone);
            if (address != null) pharmacy.setAddress(address);
        } else if (account.getRole() == Roles.WAREHOUSE) {
            Warehouse warehouse = requireWarehouse(account);
            if (phone != null) warehouse.setPhone(phone);
            if (address != null) warehouse.setAddress(address);
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unsupported account role");
        }
        // Entities are managed inside a transaction. No new database tables required.
        return toResponse(account);
    }

    @Transactional
    public void changePassword(String authenticatedEmail, ProfileDTO.ChangePasswordRequest request) {
        UserAccount account = requireAccount(authenticatedEmail);
        if (request == null || request.currentPassword() == null || request.newPassword() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password fields are required");
        }
        if (!passwordEncoder.matches(request.currentPassword(), account.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        byte[] bytes = request.newPassword().getBytes(StandardCharsets.UTF_8);
        if (request.newPassword().length() < 8 || bytes.length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "New password must be at least 8 characters and at most 72 UTF-8 bytes");
        }
        if (passwordEncoder.matches(request.newPassword(), account.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a different password");
        }

        account.setPassword(passwordEncoder.encode(request.newPassword()));
        // Old password-reset links cannot be used after changing the password.
        account.setPasswordResetTokenHash(null);
        account.setPasswordResetTokenExpiresAt(null);
        account.setPasswordResetCodeHash(null);
        account.setPasswordResetCodeExpiresAt(null);
        account.setPasswordResetAttempts(0);
        users.save(account);
    }

    private UserAccount requireAccount(String email) {
        UserAccount user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found"));
        if (user.getRole() != Roles.PHARMACY && user.getRole() != Roles.WAREHOUSE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Profile not supported for role");
        }
        return user;
    }

    private Pharmacy requirePharmacy(UserAccount user) {
        Pharmacy p = pharmacies.findByUserAccount(user);
        if (p == null || p.getPharmaceutical() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pharmacy profile not found");
        }
        return p;
    }

    private Warehouse requireWarehouse(UserAccount user) {
        Warehouse w = warehouses.findByUserAccount(user);
        if (w == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Warehouse profile not found");
        }
        return w;
    }

    private ProfileDTO.Response toResponse(UserAccount account) {
        if (account.getRole() == Roles.PHARMACY) {
            Pharmacy p = requirePharmacy(account);
            return new ProfileDTO.Response(
                    account.getId(), p.getId(), "PHARMACY",
                    p.getPharmaceutical().getFullName(), account.getEmail(),
                    p.getPharmaceutical().getPhone(), p.getPharmacyName(), p.getAddress(),
                    p.getGovernorate() == null ? null : p.getGovernorate().name(),
                    p.getLicenseNumber(),
                    account.getStatus() == null ? null : account.getStatus().name(),
                    account.isEmailVerified());
        }
        Warehouse w = requireWarehouse(account);
        return new ProfileDTO.Response(
                account.getId(), w.getId(), "WAREHOUSE", w.getFullName(),
                account.getEmail(), w.getPhone(), w.getWarehouseName(), w.getAddress(),
                w.getGovernorate() == null ? null : w.getGovernorate().name(),
                w.getLicenseNumber(),
                account.getStatus() == null ? null : account.getStatus().name(),
                account.isEmailVerified());
    }

    private static String validatePhone(String input) {
        String value = input.trim();
        if (value.length() > 20 || !value.matches("\\+?[0-9][0-9\\s()\\-]{6,19}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid phone number");
        }
        return value;
    }

    private static String validateAddress(String input) {
        String value = input.trim();
        if (value.length() < 5 || value.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Address length must be 5-200 characters");
        }
        return value;
    }
}
