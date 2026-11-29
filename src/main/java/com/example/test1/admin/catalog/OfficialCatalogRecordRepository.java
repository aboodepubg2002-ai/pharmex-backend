package com.example.test1.admin.catalog;

import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OfficialCatalogRecordRepository extends JpaRepository<OfficialCatalogRecord,String> {
    List<OfficialCatalogRecord> findByReviewStatusOrderBySourceProductIdAsc(String status, Pageable page);
    long countByReviewStatus(String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM OfficialCatalogRecord r WHERE r.reviewStatus = :status ORDER BY r.sourceProductId ASC")
    List<OfficialCatalogRecord> lockByStatus(@Param("status") String status, Pageable page);
}
