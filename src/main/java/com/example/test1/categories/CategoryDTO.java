package com.example.test1.categories;

import java.time.Instant;
import java.util.UUID;

import lombok.Builder;

public class CategoryDTO {
    @Builder 
    public static record CategoryRequest(
        String nameAr ,
        String nameEn ,
        String imageUrl 
    ) {
    }
    
    @Builder 
    public static record CategoryResponse(
        UUID id ,
        String nameAr ,
        String nameEn ,
        String imageUrl ,
        Instant date
    ) {
    }

}
