package com.example.test1.security.auth;

import java.util.UUID;

import com.example.test1.shared.Governorate;
import com.example.test1.userAccount.VerificationStatus;

import lombok.Builder;

public class AuthDTO {
    
    @Builder 
    public static record SignUpRequest(
        String fullName ,
        String facilityName ,
        String address ,
        Governorate governorate ,
        String licenseNumber ,
        String email ,
        String password ,
        Roles role ,
        String phone ,
        String idCardFrontImageUrl ,
        String idCardBackImageUrl ,
        String professionalLicenseOrcertificateImageUrl
    ) {
    }

    @Builder 
     public static record SignUpResponse(
        UUID id ,
        String fullName ,
        String facilityName ,
        String address ,
        Governorate governorate ,
        String licenseNumber ,
        String email ,
        Roles role ,
        VerificationStatus status ,
        String phone ,
        String idCardFrontImageUrl ,
        String idCardBackImageUrl ,
        String professionalLicenseOrcertificateImageUrl
    ) {
    }

    @Builder 
    public static record LogIn(
        String email ,
        String password
    ) {
    }

    public record ResendVerificationRequest(
        String email
    ) {
    }




public record ForgotPasswordRequest(
        String email
) {
}

@Builder 
public record LogInResponse(
    UUID id ,
    String email ,
    String phone ,
    String role
) {
}

}




