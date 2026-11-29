package com.example.test1.pharmacy;

import java.util.UUID;

import lombok.Builder;

public class PharmacyDTO {

    @Builder 
    public static record PharmacyRequest(
        String pharmacyName ,
        String address ,
        String licenseNumber ,
        UUID pharmaceuticalId 
    ) {
    }

    @Builder 
    public static record PharmacyResponse(
        UUID id ,
        String pharmacyName ,
        String address ,
        String licenseNumber ,
        UUID pharmaceuticalId 
    ) {
    }
}
