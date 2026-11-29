package com.example.test1.admin.pharmacies;

import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.security.auth.Roles;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.VerificationStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AdminPharmacyService {
    private final AdminPharmacyRepository pharmacies;
    private final AdminPharmacyAccountRepository accounts;
    private final AdminPharmacyOrderRepository orders;
    private final AdminPharmacyReviewRepository reviews;

    public AdminPharmacyService(AdminPharmacyRepository pharmacies,
                                AdminPharmacyAccountRepository accounts,
                                AdminPharmacyOrderRepository orders,
                                AdminPharmacyReviewRepository reviews) {
        this.pharmacies = pharmacies;
        this.accounts = accounts;
        this.orders = orders;
        this.reviews = reviews;
    }

    private record Activity(long total, Instant last) {}

    @Transactional(readOnly = true)
    public AdminPharmacyDTO.PageResult list(String q, String status, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page or size");
        }
        String search = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        if (search.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search query too long");
        }
        // Treat user input as literal text, not SQL wildcard syntax.
        String pattern = "%" + search.replace("\\", "\\\\")
                .replace("%", "\\%").replace("_", "\\_") + "%";
        // A literal filter only, not arbitrary database field or sort expression.
        VerificationStatus filter = parseFilter(status);
        var results = pharmacies.search(filter, pattern, PageRequest.of(page, size));
        List<UUID> ids = results.getContent().stream().map(Pharmacy::getId).toList();
        Map<UUID, Activity> activity = activities(ids);
        Instant since = Instant.now().minus(30, ChronoUnit.DAYS);
        List<AdminPharmacyDTO.Summary> rows = results.getContent().stream()
                .map(p -> summary(p, activity.get(p.getId()), since)).toList();
        return new AdminPharmacyDTO.PageResult(rows, page, size,
                results.getTotalElements(), results.getTotalPages());
    }

    @Transactional(readOnly = true)
    public AdminPharmacyDTO.Stats stats() {
        long total = pharmacies.count();
        Map<String, Long> byStatus = new HashMap<>();
        for (Object[] row : pharmacies.countsByStatus()) {
            byStatus.put(row[0] == null ? "UNKNOWN" : ((VerificationStatus) row[0]).name(),
                    ((Number) row[1]).longValue());
        }
        return new AdminPharmacyDTO.Stats(total,
                byStatus.getOrDefault("PENDING", 0L),
                byStatus.getOrDefault("APPROVED", 0L),
                byStatus.getOrDefault("REJECTED", 0L),
                byStatus.getOrDefault("SUSPENDED", 0L),
                orders.activeLast30Days(Instant.now().minus(30, ChronoUnit.DAYS)));
    }

    @Transactional(readOnly = true)
    public AdminPharmacyDTO.Details details(UUID id) {
        Pharmacy p = pharmacies.findDetails(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Pharmacy not found"));
        var a = activities(List.of(id)).get(id);
        var pharmacist = p.getPharmaceutical();
        List<AdminPharmacyDTO.ReviewEvent> history = reviews
                .findTop20ByPharmacyIdOrderByCreatedAtDesc(id).stream()
                .map(r -> new AdminPharmacyDTO.ReviewEvent(r.getOldStatus(),
                        r.getNewStatus(), r.getReason(), r.getAdminEmail(), r.getCreatedAt()))
                .toList();
        return new AdminPharmacyDTO.Details(
                summary(p, a, Instant.now().minus(30, ChronoUnit.DAYS)),
                pharmacist == null ? null : pharmacist.getCertificateImageUrl(),
                pharmacist == null ? null : pharmacist.getIdCardFrontImageUrl(),
                pharmacist == null ? null : pharmacist.getIdCardBackImageUrl(),
                history);
    }

    @Transactional
    public AdminPharmacyDTO.Details changeStatus(UUID id, String adminEmail,
                                                   AdminPharmacyDTO.ChangeStatusRequest request) {
        if (request == null || request.status() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target status is required");
        }
        final String target = request.status().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED", "SUSPENDED", "PENDING").contains(target)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported status");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.length() > 500 || ((target.equals("REJECTED") || target.equals("SUSPENDED"))
                && reason.length() < 10)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Reason must be 10-500 characters for rejection/suspension");
        }
        Pharmacy p = pharmacies.findForUpdate(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Pharmacy not found"));
        UserAccount user = accounts.lockById(p.getUserAccount().getId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User account not found"));
        if (user.getRole() != Roles.PHARMACY) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not a pharmacy account");
        }
        String previous = user.getStatus() == null ? "PENDING" : user.getStatus().name();
        if (previous.equals(target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Status already set");
        }
        boolean allowed = switch (target) {
            case "APPROVED" -> Set.of("PENDING", "REJECTED", "SUSPENDED").contains(previous);
            case "REJECTED" -> previous.equals("PENDING");
            case "SUSPENDED" -> previous.equals("APPROVED");
            case "PENDING" -> Set.of("REJECTED", "SUSPENDED").contains(previous);
            default -> false;
        };
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Status transition not allowed");
        }
        if (target.equals("APPROVED")) {
            if (!user.isEmailVerified()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cannot approve: email verification is not complete");
            }
            if (p.getLicenseNumber() == null || p.getLicenseNumber().isBlank() ||
                    p.getPharmaceutical() == null ||
                    p.getPharmaceutical().getCertificateImageUrl() == null ||
                    p.getPharmaceutical().getCertificateImageUrl().isBlank()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cannot approve: licensing evidence is incomplete");
            }
            if (reason.isBlank()) reason = "License and identity documents manually reviewed";
        }
        var admin = accounts.findByEmail(adminEmail).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin not found"));
        if (admin.getRole() != Roles.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin role required");
        }
        // Requires enum constants APPROVED, REJECTED, SUSPENDED, PENDING.
        user.setStatus(VerificationStatus.valueOf(target));
        accounts.save(user);
        reviews.save(new AdminPharmacyReview(id, admin.getId(), adminEmail,
                previous, target, reason));
        // Return inside the same transaction; updated row is visible to this read.
        return details(id);
    }

    private Map<UUID, Activity> activities(List<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        Map<UUID, Activity> map = new HashMap<>();
        for (Object[] row : orders.activity(ids)) {
            map.put((UUID) row[0], new Activity(((Number) row[1]).longValue(), (Instant) row[2]));
        }
        return map;
    }

    private AdminPharmacyDTO.Summary summary(Pharmacy p, Activity activity, Instant since) {
        var u = p.getUserAccount();
        var pharmacist = p.getPharmaceutical();
        Instant last = activity == null ? null : activity.last();
        return new AdminPharmacyDTO.Summary(
                p.getId(), u.getId(), p.getPharmacyName(),
                pharmacist == null ? "" : pharmacist.getFullName(),
                u.getEmail(), pharmacist == null ? "" : pharmacist.getPhone(),
                p.getAddress(), p.getGovernorate() == null ? null : p.getGovernorate().name(),
                p.getLicenseNumber(), u.getStatus() == null ? "PENDING" : u.getStatus().name(),
                u.isEmailVerified(), activity == null ? 0 : activity.total(),
                last, last != null && !last.isBefore(since));
    }

    private VerificationStatus parseFilter(String status) {
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ALL")) return null;
        try {
            return VerificationStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid status filter");
        }
    }
}
