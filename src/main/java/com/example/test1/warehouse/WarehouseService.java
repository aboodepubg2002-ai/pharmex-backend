package com.example.test1.warehouse;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import com.example.test1.userAccount.UserAccountRepository;
import com.example.test1.utils.UtilsSecurity;

import lombok.AllArgsConstructor;

@Service 
@AllArgsConstructor 
public class WarehouseService {
    private final WarehouseRepository warehouseRepository;
    private final UserAccountRepository userAccountRepository;



    @PreAuthorize ("@utilsSecurity.isOwner(#id)")
    public WarehouseDTO.WarehouseResponse getOneWarehouse(UUID id){
        Warehouse warehouse = warehouseRepository.findById(id)
            .orElseThrow(
                () -> new RuntimeException("لا يوجد هذا المستودع")
            );


            return mapToResponse(warehouse);
    }

    public  List <WarehouseDTO.WarehouseResponse> getAllWarehouses(){
        List <Warehouse> warehouses = warehouseRepository.findAll();
        return mapToResonses(warehouses);
    }

    private WarehouseDTO.WarehouseResponse mapToResponse(Warehouse warehouse){
        return WarehouseDTO.WarehouseResponse.builder()
            .id(warehouse.getId())
            .warehouseName(warehouse.getWarehouseName())
            .fullName(warehouse.getFullName())
            .phone(warehouse.getPhone())
            .idCardFrontImageUrl(warehouse.getIdCardFrontImageUrl())
            .idCardBackImageUrl(warehouse.getIdCardBackImageUrl())
            .professionalLicenseOrcertificateImageUrl(warehouse.getProfessionalLicenseImageUrl())
            .userAccountId(warehouse.getUserAccount().getId())
            .build();
    }

    private List<WarehouseDTO.WarehouseResponse> mapToResonses(List <Warehouse> warehouses){
        List<WarehouseDTO.WarehouseResponse> warehouseResponses = new ArrayList<>();
        for(int i = 0 ; i < warehouses.size() ; i ++){
            warehouseResponses.add(mapToResponse(warehouses.get(i)));
        }
        if(warehouseResponses.isEmpty()){
            throw new RuntimeException("حدث خطأ");
        }

        return warehouseResponses;
    }
}
