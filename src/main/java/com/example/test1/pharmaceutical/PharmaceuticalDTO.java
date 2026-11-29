package com.example.test1.pharmaceutical;

import java.util.UUID;

import lombok.Builder;

public class PharmaceuticalDTO {
    
    @Builder
    public static record PharmaceuticalRequest(
        String fullName ,
        String email ,
        String phone ,
        String syndicateMembershipNumber 
        
    ) {
    }

    @Builder
    public static record PharmaceuticalRespose(
        UUID id,
        String firstName ,
        String middleName ,
        String lastName ,
        String email ,
        String phone ,
        String syndicateMembershipNumber 
    ) {
    }

}
