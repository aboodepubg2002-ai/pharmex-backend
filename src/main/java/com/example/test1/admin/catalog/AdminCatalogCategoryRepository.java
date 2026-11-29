package com.example.test1.admin.catalog;

import com.example.test1.categories.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface AdminCatalogCategoryRepository extends JpaRepository<Category,UUID> {
    Optional<Category> findByNameEn(String nameEn);
}
