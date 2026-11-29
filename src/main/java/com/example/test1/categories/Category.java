package com.example.test1.categories;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity 
@Getter 
@Setter 
@AllArgsConstructor 
@NoArgsConstructor 
@Builder 
public class Category {
    @Id 
    @GeneratedValue (generator = "UUID")
    @UuidGenerator 
    private UUID id ;

    @Column (name = "name_ar" , nullable = false , unique = true , length = 100)
    private String nameAr;

    @Column (name = "name_en" , nullable = false , unique = true , length = 100)
    private String nameEn;

    @Column (name = "image_url" , nullable = false , unique = true , length = 255)
    private String imageUrl ;

    @Column (nullable = false)
    private Instant date;
}
