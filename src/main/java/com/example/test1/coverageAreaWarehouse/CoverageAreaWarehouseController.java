package com.example.test1.coverageAreaWarehouse;


import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.AllArgsConstructor;



@RestController
@RequestMapping("/api/coverageAreasWarehouses")
@AllArgsConstructor
public class CoverageAreaWarehouseController {
    private final CoverageAreaWarehouseService coverageAreaWarehouseService;

   

    @PostMapping
    public CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponse createCoverageAreaWarehouse(@RequestBody
        CoverageAreaWarehouseDTO.CoverageAreaWarehouseRequest request){
       return coverageAreaWarehouseService.createCoverageAreaWarehouse(request);
    }

    @GetMapping("/warehouse/{id}")
    public CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList getOneCoverageWarehouse(@PathVariable("id") UUID warehouseId){
        return coverageAreaWarehouseService.getOneCoverageAreaWarehouse(warehouseId);
    }

    @GetMapping("/coverageArea/{id}")
    public CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList2 getOneCoverageWarehouseFromCoverage(@PathVariable("id") UUID coverageId){
        return coverageAreaWarehouseService.getOneCoverageAreaWarehouseFromcoverage(coverageId);
    }
}
