package com.example.test1.coverageAreaWarehouse;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;


@Repository
public interface CoverageAreaWarehouseRepository extends JpaRepository<CoverageAreaWarehouse , UUID>{
   List <CoverageAreaWarehouse> findByWarehouseId(UUID warehouseId);

   List <CoverageAreaWarehouse> findByCoverageAreaId(UUID coverageId);
}
