package com.example.test1.account.approval;

import java.time.Instant;

public final class AccountApprovalDTO {
    private AccountApprovalDTO() {}

    public record StatusResponse(
            String role,
            String status,
            boolean emailVerified,
            String facilityName,
            Instant checkedAt
    ) {}
}
