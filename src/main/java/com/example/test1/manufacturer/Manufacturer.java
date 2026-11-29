package com.example.test1.manufacturer;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import java.util.UUID;

@Entity
@Table(name = "manufacturer")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class Manufacturer {
    @Id @GeneratedValue(generator="UUID") @UuidGenerator
    private UUID id;

    // Official label, preserved verbatim. NOT the same as a warehouse account.
    @Column(name="official_name_ar", nullable=false, length=255, unique=true)
    private String officialNameAr;

    @Column(name="short_name_ar", length=255)
    private String shortNameAr;

    @Column(name="name_en", length=255)
    private String nameEn;
}
