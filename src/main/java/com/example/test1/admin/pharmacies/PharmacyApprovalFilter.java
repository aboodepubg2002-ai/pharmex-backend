package com.example.test1.admin.pharmacies;

import com.example.test1.security.auth.Roles;
import com.example.test1.userAccount.UserAccount;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Defense in depth: reject old JWTs for rejected/suspended/unapproved pharmacies.
 * Must be inserted AFTER JwtAuthFilter in SecurityConfig.
 * Does not affect ADMIN / WAREHOUSE roles or public email verification endpoints.
 */
public class PharmacyApprovalFilter extends OncePerRequestFilter {
    private final AdminPharmacyAccountRepository accounts;

    public PharmacyApprovalFilter(AdminPharmacyAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean pharmacy = auth != null && auth.isAuthenticated() &&
                auth.getAuthorities().stream()
                        .anyMatch(a -> a.getAuthority().equals("ROLE_PHARMACY"));
        if (pharmacy) {
            UserAccount account = accounts.findByEmail(auth.getName()).orElse(null);
            if (account == null || account.getRole() != Roles.PHARMACY ||
                    !account.isEmailVerified() || account.getStatus() == null ||
                    !"APPROVED".equals(account.getStatus().name())) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN,
                        "Pharmacy account requires admin approval");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
