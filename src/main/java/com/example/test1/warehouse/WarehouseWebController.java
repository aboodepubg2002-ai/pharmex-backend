package com.example.test1.warehouse;



import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController 
public class WarehouseWebController {

    @GetMapping("/warehouse")
    public String redirectWarehouse() {
        return "redirect:/warehouse/";
    }

    @GetMapping("/warehouse/")
    public String warehouseHome() {
        return "forward:/warehouse/index.html";
    }
}

