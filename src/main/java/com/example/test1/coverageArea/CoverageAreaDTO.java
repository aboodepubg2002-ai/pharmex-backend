package com.example.test1.coverageArea;

import java.util.UUID;

import lombok.Builder;

public class CoverageAreaDTO {
    
    @Builder
    public static record CoverageAreaRequset(
        String name
    ) {
    }

    @Builder
    public static record CoverageAreaResponse(
        UUID id,
        String name
    ) {
    }
}
