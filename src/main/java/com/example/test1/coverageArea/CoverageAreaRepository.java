package com.example.test1.coverageArea;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CoverageAreaRepository extends JpaRepository<CoverageArea , UUID>{

}
