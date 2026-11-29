package com.example.test1.warehousProduct;

import java.math.BigDecimal;
import java.util.UUID;



import lombok.Builder;

public class WarehouseProductDTO {
    @Builder 
    public static record WarehouseProductRequest(
        BigDecimal price ,
        int quantity ,
        UUID wareHouseId ,
        UUID productId
    ) {
    }

    @Builder 
    public static record WarehouseProductResponse(
        UUID id ,
        BigDecimal price ,
        int quantity ,
        UUID wareHouseId ,
        UUID productId
    ) {
    }

    
}
