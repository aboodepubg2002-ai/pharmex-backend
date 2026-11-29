package com.example.test1.admin.catalog;

import com.example.test1.product.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AdminCatalogProductRepository extends JpaRepository<Product,UUID> {}
