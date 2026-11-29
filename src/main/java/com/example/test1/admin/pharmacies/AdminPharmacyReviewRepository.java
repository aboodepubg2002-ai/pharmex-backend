package com.example.test1.admin.pharmacies;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AdminPharmacyReviewRepository extends JpaRepository<AdminPharmacyReview, UUID> {
    List<AdminPharmacyReview> findTop20ByPharmacyIdOrderByCreatedAtDesc(UUID pharmacyId);
}
