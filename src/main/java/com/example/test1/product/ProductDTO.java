package com.example.test1.product;

import java.time.Instant;
import java.util.UUID;

import lombok.Builder;

public class ProductDTO {

    @Builder 
    public static record ProductRequest(
        String nameAr ,
        String nameEn ,
        String descAr ,
        String descEn ,
        String imageUrl ,
        UUID categoryId
    ) {
    }

    @Builder 
    public static record ProductResponse(
        UUID id ,
        String nameAr ,
        String nameEn ,
        String descAr ,
        String descEn ,
        String imageUrl ,
        Instant createdAt ,
        boolean active ,
        UUID categoryId
    ) {
    }
}
