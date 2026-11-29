package com.example.test1.warehouse;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.AllArgsConstructor;

@RestController 
@AllArgsConstructor 
@RequestMapping ("/api/warehouses")
public class WarehouseController {
    private final WarehouseService warehouseService;

    @GetMapping ("/{id}")
    public ResponseEntity<WarehouseDTO.WarehouseResponse> getOneWarehouse(@PathVariable UUID id){
        return ResponseEntity.status(HttpStatus.OK).body(warehouseService.getOneWarehouse(id));
    }

    @GetMapping 
    public ResponseEntity<List<WarehouseDTO.WarehouseResponse>> getAllWarehouses(){
        return ResponseEntity.status(HttpStatus.OK).body(warehouseService.getAllWarehouses());
    }
}
