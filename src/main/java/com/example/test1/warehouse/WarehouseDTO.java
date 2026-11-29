package com.example.test1.warehouse;

import java.time.LocalDateTime;
import java.util.UUID;

import lombok.Builder;

@Builder
public class WarehouseDTO {
    public static record warehouseRequest(
        String warehouseName ,
        String responsiblePersonName ,
        String salesNumber ,  
        String warehouseLicenseImageUrl ,
        String managerIdImageUrl ,
        String email ,
        String phone
    ) {
    }

    @Builder
    public static record WarehouseResponse(
        UUID   id ,
        String warehouseName ,
        String fullName ,
        String phone ,
        String idCardFrontImageUrl ,
        String idCardBackImageUrl ,
        String professionalLicenseOrcertificateImageUrl ,
        UUID   userAccountId
    ) {
    }
}
