package com.example.test1.coverageArea;

import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.AllArgsConstructor;

@Service
@AllArgsConstructor
public class CoverageAreaService {
    private final CoverageAreaRepository coverageAreaRepository;

    public CoverageAreaDTO.CoverageAreaResponse createOneCoverage(CoverageAreaDTO.CoverageAreaRequset requset){
        CoverageArea coverageArea = new CoverageArea();
        coverageArea.setName(requset.name());
        coverageAreaRepository.save(coverageArea);
        
        return mapToResponse(coverageArea);
    }

    public CoverageAreaDTO.CoverageAreaResponse getOneCoverage(UUID id){
        CoverageArea coverageArea = coverageAreaRepository.findById(id).get();
        return mapToResponse(coverageArea);
    }


    private CoverageAreaDTO.CoverageAreaResponse mapToResponse(CoverageArea coverageArea){
        return CoverageAreaDTO.CoverageAreaResponse.builder()
            .id(coverageArea.getId())
            .name(coverageArea.getName())
            .build();
    }
}
