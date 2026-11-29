package com.example.test1.coverageAreaWarehouse;

import java.util.List;
import java.util.UUID;

import com.example.test1.coverageArea.CoverageArea;


import lombok.Builder;

@Builder
public class CoverageAreaWarehouseDTO {
    public record CoverageAreaWarehouseRequest(
    UUID warehouseId,
    UUID coverageAreaId
) {}
    
    @Builder
    public static record CoverageAreaWarehouseResponse(
        UUID id ,
        UUID coverageAreaId ,
        UUID warehouseId 
    ) {
    }

    @Builder
    public static record CoverageAreaWarehouseResponseList(
       List <UUID> coverageArea
    ) {
    }

    @Builder
    public static record CoverageAreaWarehouseResponseList2(
       List <UUID> warehouse
    ) {
    }
}
