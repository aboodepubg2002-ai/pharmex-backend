package com.example.test1.profile;

import java.util.UUID;

/** Profile response is intentionally independent from AuthDTO.LogInResponse. */
public final class ProfileDTO {
    private ProfileDTO() {}

    public record Response(
            UUID accountId,
            UUID facilityId,
            String role,
            String fullName,
            String email,
            String phone,
            String facilityName,
            String address,
            String governorate,
            String licenseNumber,
            String accountStatus,
            boolean emailVerified
    ) {}

    /** Only low-risk contact fields may be edited without an admin review. */
    public record UpdateRequest(String phone, String address) {}

    public record ChangePasswordRequest(String currentPassword, String newPassword) {}
}
