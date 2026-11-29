package com.example.test1.categories;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import lombok.AllArgsConstructor;

@Service 
@AllArgsConstructor 
public class CategoryService {
    private final CategoryRepository categoryRepository;

    public List<CategoryDTO.CategoryResponse> getAllGategory(){
        List <Category> categories = categoryRepository.findAll();
        return mapToResponses(categories);
    }

    public CategoryDTO.CategoryResponse createCategory(CategoryDTO.CategoryRequest request){
        Category category = Category.builder()
            .nameAr(request.nameAr())
            .nameEn(request.nameEn())
            .imageUrl(request.imageUrl())
            .date(Instant.now())
            .build();

            categoryRepository.save(category);

            return mapToResponse(category);
    }


    private CategoryDTO.CategoryResponse mapToResponse(Category category){
        return CategoryDTO.CategoryResponse.builder()
            .id(category.getId())
            .nameAr(category.getNameAr())
            .nameEn(category.getNameEn())
            .imageUrl(category.getImageUrl())
            .date(category.getDate())
            .build();
    }

    private List<CategoryDTO.CategoryResponse> mapToResponses(List <Category> categories){
        List<CategoryDTO.CategoryResponse> categoryResponses = new ArrayList<>();

        for(int i = 0 ; i < categories.size() ; i++){
            categoryResponses.add(mapToResponse(categories.get(i)));
        }

        return categoryResponses;
    }
}
