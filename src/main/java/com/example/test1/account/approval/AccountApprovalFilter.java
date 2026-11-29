package com.example.test1.account.approval;

import com.example.test1.security.auth.Roles;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Run AFTER JwtAuthFilter inside the SecurityFilterChain.
 * Replaces the previous PharmacyApprovalFilter: handles both PHARMACY and WAREHOUSE.
 * Do NOT annotate with @Component, to prevent a second servlet registration.
 * Verifies database state on EVERY authenticated business request, including old JWTs.
 */
public class AccountApprovalFilter extends OncePerRequestFilter {
    private final UserAccountRepository users;

    public AccountApprovalFilter(UserAccountRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            chain.doFilter(request, response);
            return;
        }

        boolean isClientAccount = auth.getAuthorities().stream().anyMatch(a ->
                "ROLE_PHARMACY".equals(a.getAuthority()) || "ROLE_WAREHOUSE".equals(a.getAuthority()));
        if (!isClientAccount) {
            chain.doFilter(request, response);
            return;
        }

        // Exact allowlist: pending/rejected/suspended users can check only THEIR status.
        String path = request.getServletPath();
        if ("/api/account/approval-status".equals(path)) {
            chain.doFilter(request, response);
            return;
        }

        UserAccount account = users.findByEmail(auth.getName()).orElse(null);
        boolean accountTypeValid = account != null &&
                (account.getRole() == Roles.PHARMACY || account.getRole() == Roles.WAREHOUSE);
        if (!accountTypeValid || !account.isEmailVerified() || account.getStatus() == null ||
                !"APPROVED".equals(account.getStatus().name())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setCharacterEncoding("UTF-8");
            response.setContentType("application/json");
            response.getWriter().write("{\"code\":\"ACCOUNT_APPROVAL_REQUIRED\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
