package com.example.test1.admin.pharmacies;

import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.userAccount.VerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;
import java.util.UUID;

public interface AdminPharmacyRepository extends JpaRepository<Pharmacy, UUID> {
    @EntityGraph(attributePaths = {"userAccount", "pharmaceutical"})
    @Query(value = """
            select p from Pharmacy p join p.userAccount u join p.pharmaceutical ph
            where (:status is null or u.status = :status)
              and (:pattern = '%' or
                   lower(p.pharmacyName) like :pattern or
                   lower(ph.fullName) like :pattern or
                   lower(u.email) like :pattern or
                   lower(ph.phone) like :pattern or
                   lower(p.licenseNumber) like :pattern)
            order by p.pharmacyName, p.id
            """,
            countQuery = """
            select count(p) from Pharmacy p join p.userAccount u join p.pharmaceutical ph
            where (:status is null or u.status = :status)
              and (:pattern = '%' or
                   lower(p.pharmacyName) like :pattern or
                   lower(ph.fullName) like :pattern or
                   lower(u.email) like :pattern or
                   lower(ph.phone) like :pattern or
                   lower(p.licenseNumber) like :pattern)
            """)
    Page<Pharmacy> search(@Param("status") VerificationStatus status,
                          @Param("pattern") String pattern, Pageable pageable);

    @EntityGraph(attributePaths = {"userAccount", "pharmaceutical"})
    @Query("select p from Pharmacy p where p.id = :id")
    Optional<Pharmacy> findDetails(@Param("id") UUID id);

    // Lock the account row (not the pharmacy row) in service for serialized approval decisions.
    @Query("select p from Pharmacy p where p.id = :id")
    Optional<Pharmacy> findForUpdate(@Param("id") UUID id);

    @Query("select u.status, count(p) from Pharmacy p join p.userAccount u group by u.status")
    java.util.List<Object[]> countsByStatus();
}
