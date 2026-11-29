package com.example.test1.categories;

import com.example.test1.security.auth.AuthService;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.AllArgsConstructor;

@RestController 
@RequestMapping ("/api/categories")
@AllArgsConstructor 
public class CategoryController {

    private final CategoryService categoryService;



    @PostMapping 
    public ResponseEntity<CategoryDTO.CategoryResponse> createCategory(@RequestBody CategoryDTO.CategoryRequest request){
        return ResponseEntity.status(HttpStatus.OK).body(categoryService.createCategory(request));
    }

    @GetMapping 
    public ResponseEntity<List<CategoryDTO.CategoryResponse>> getAllCategories(){
        return ResponseEntity.status(HttpStatus.OK).body(categoryService.getAllGategory());
    }

}
