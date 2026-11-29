package com.example.test1.pharmacy;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import com.example.test1.pharmaceutical.PharmaceuticalRepository;
import com.example.test1.utils.UtilsSecurity;

import lombok.AllArgsConstructor;

@Service 
@AllArgsConstructor 
public class PharmacyService {
    private final PharmacyRepository pharmacyRepository;
    private final PharmaceuticalRepository pharmaceuticalRepository;


    public PharmacyDTO.PharmacyResponse createPharmacy(PharmacyDTO.PharmacyRequest request){
        Pharmacy pharmacy = Pharmacy.builder()
            .pharmacyName(request.pharmacyName())
            .address(request.address())
            .licenseNumber(request.licenseNumber())
            .pharmaceutical(pharmaceuticalRepository.findById(request.pharmaceuticalId()).get())
            .build();

            pharmacyRepository.save(pharmacy);


            return mapToResponse(pharmacy);
    }

    @PreAuthorize ("@utilsSecurity.isOwnerPharmacy(#id)")
    public PharmacyDTO.PharmacyResponse getOnePharmacy(UUID id){
        Pharmacy pharmacy = pharmacyRepository.findById(id).get();
        return mapToResponse(pharmacy);
    }


    private PharmacyDTO.PharmacyResponse mapToResponse(Pharmacy pharmacy){
        return PharmacyDTO.PharmacyResponse.builder()
        .id(pharmacy.getId())
            .pharmacyName(pharmacy.getPharmacyName())
            .address(pharmacy.getAddress())
            .licenseNumber(pharmacy.getLicenseNumber())
            .pharmaceuticalId(pharmacy.getPharmaceutical().getId())
            .build();
    }
}
