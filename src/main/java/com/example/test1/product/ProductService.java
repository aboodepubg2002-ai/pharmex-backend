package com.example.test1.product;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.example.test1.categories.CategoryRepository;

import lombok.AllArgsConstructor;

@Service 
@AllArgsConstructor 
public class ProductService {
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductDTO.ProductResponse createOneProduct(ProductDTO.ProductRequest request){
        Product product = Product.builder()
            .nameAr(request.nameAr())
            .nameEn(request.nameEn())
            .descriptionAr(request.descAr())
            .descriptionEn(request.descEn())
            .imageUrl(request.imageUrl())
            .createdAt(Instant.now())
            .category(categoryRepository.findById(request.categoryId()).get())
            .build();

            productRepository.save(product);

            return mapToResponse(product);
    }

    public ProductDTO.ProductResponse getOneProduct(UUID productId){
        Product product = productRepository.findById(productId).get();
        return mapToResponse(product);
    }

    public List<ProductDTO.ProductResponse> getAllProduct(){
        List <Product> products = productRepository.findAll();
        return mapToResponseList(products);
    }

    private ProductDTO.ProductResponse mapToResponse(Product product){
        return ProductDTO.ProductResponse.builder()
            .id(product.getId())
            .nameAr(product.getNameAr())
            .nameEn(product.getNameEn())
            .descAr(product.getDescriptionAr())
            .descEn(product.getDescriptionEn())
            .imageUrl(product.getImageUrl())
            .createdAt(product.getCreatedAt())
            .active(product.isActive())
            .categoryId(product.getCategory().getId())
            .build();
    }

    private List<ProductDTO.ProductResponse> mapToResponseList(List<Product> products){
        List<ProductDTO.ProductResponse> productResponses = new ArrayList<>();
        for(int i = 0 ; i < products.size() ; i++){
            productResponses.add(mapToResponse(products.get(i)));
        }
        return productResponses;
    }
}
