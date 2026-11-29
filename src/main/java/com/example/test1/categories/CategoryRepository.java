package com.example.test1.categories;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository 
public interface CategoryRepository extends JpaRepository<Category , UUID>{

}
