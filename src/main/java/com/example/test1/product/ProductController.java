package com.example.test1.product;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.AllArgsConstructor;

@RestController 
@RequestMapping ("/api/products")
@AllArgsConstructor 
public class ProductController {
    private final ProductService productService;
    private final ProductRepository productRepository;

    @PostMapping 
    public ResponseEntity<ProductDTO.ProductResponse> 
    createOneProduct(@RequestBody ProductDTO.ProductRequest request){

        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createOneProduct(request));
    }

    @GetMapping ("/{id}")
    public ResponseEntity<ProductDTO.ProductResponse> getOneProduct(@PathVariable ("id") UUID id){
        return ResponseEntity.status(HttpStatus.OK).body(productService.getOneProduct(id));
    }

    @GetMapping 
    public List<Product> getAllProducts(){
        return productRepository.findAll();
    }
}
