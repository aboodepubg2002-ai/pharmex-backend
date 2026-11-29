package com.example.test1.coverageAreaWarehouse;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.test1.coverageArea.CoverageArea;
import com.example.test1.coverageArea.CoverageAreaRepository;
import com.example.test1.warehouse.WarehouseRepository;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class CoverageAreaWarehouseService {
    private final CoverageAreaWarehouseRepository coverageAreaWarehouseRepository;
    private final WarehouseRepository warehouseRepository;
    private final CoverageAreaRepository coverageAreaRepository;
   

    public CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList getOneCoverageAreaWarehouse(UUID id){
    List < CoverageAreaWarehouse > caw = coverageAreaWarehouseRepository.findByWarehouseId(id);
    List <UUID> cc = new ArrayList();;
        for(int i = 0 ; i < caw.size() ; i++){
            UUID ca = caw.get(i).getCoverageArea().getId();
             
            cc.add(ca);
        }

    return mapToResponse2(cc);
         
    }

    public CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList2 getOneCoverageAreaWarehouseFromcoverage(UUID id){
    List < CoverageAreaWarehouse > caw = coverageAreaWarehouseRepository.findByCoverageAreaId(id);
    List <UUID> cc = new ArrayList();;
        for(int i = 0 ; i < caw.size() ; i++){
            UUID ca = caw.get(i).getWarehouse().getId();
             
            cc.add(ca);
        }

    return mapToResponse3(cc);
         
    }

    public CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponse createCoverageAreaWarehouse(CoverageAreaWarehouseDTO.CoverageAreaWarehouseRequest request){
        CoverageAreaWarehouse coverageAreaWareHouse = new CoverageAreaWarehouse();

        coverageAreaWareHouse.setWarehouse(warehouseRepository.findById(request.warehouseId())
            .orElseThrow(() -> new RuntimeException("Warehose not found")));
        coverageAreaWareHouse.setCoverageArea(coverageAreaRepository.findById(request.coverageAreaId())
        .orElseThrow(() -> new RuntimeException("CoverageArea not found")));

                              coverageAreaWarehouseRepository.save(coverageAreaWareHouse);

                              return mapToResponse(coverageAreaWareHouse);
    }


    private CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponse mapToResponse(CoverageAreaWarehouse coverageAreaWarehouse){
       return CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponse.builder()
            .id(coverageAreaWarehouse.getId())
            .coverageAreaId(coverageAreaWarehouse.getCoverageArea().getId())
            .warehouseId(coverageAreaWarehouse.getWarehouse().getId())
            .build();
    }

    private CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList mapToResponse2(List <UUID> coverageArea){
        CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList coverageAreaWarehouseResponseList = 
            CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList.builder()
                                                                      .coverageArea(coverageArea)
                                                                      .build();
                                                                      return coverageAreaWarehouseResponseList;
    }

    private CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList2 mapToResponse3(List <UUID> warehouse){
        CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList2 coverageAreaWarehouseResponseList2 = 
            CoverageAreaWarehouseDTO.CoverageAreaWarehouseResponseList2.builder()
                                                                      .warehouse(warehouse)
                                                                      .build();
                                                                      return coverageAreaWarehouseResponseList2;
    }
}
