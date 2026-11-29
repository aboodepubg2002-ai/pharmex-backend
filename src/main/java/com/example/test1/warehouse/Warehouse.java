package com.example.test1.warehouse;

import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import com.example.test1.shared.Governorate;
import com.example.test1.userAccount.UserAccount;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@AllArgsConstructor 
@NoArgsConstructor 
@Getter 
@Setter 
@Builder 
public class Warehouse {
    @Id
    @GeneratedValue(generator = "UUID")
    @UuidGenerator
    private UUID id;

    @Column(name = "warehouse_name" , nullable = false , length = 100)
    private String warehouseName;

    @Column(name = "address" , nullable = false , length = 200)
    private String address;

    @Enumerated (EnumType.STRING)
    private Governorate governorate;

    @Column (name = "license_number" , nullable = false )
    private String licenseNumber;
  

   @Column (name = "full_name" , nullable = false , length = 100)
    private String fullName;


    @Column(name = "phone" , nullable = false , length = 20)
    private String phone;

    @Column(name = "id_card_front_image_url" , nullable = false )
    private String idCardFrontImageUrl;

    @Column(name = "id_card_back_image_url" , nullable = false )
    private String idCardBackImageUrl;

    @Column(name = "professional_license_image_url" , nullable = false )
    private String professionalLicenseImageUrl ;

    @OneToOne (fetch = FetchType.LAZY , cascade = CascadeType.PERSIST)
    @JoinColumn(name = "user_account_id" , nullable = false )
    private UserAccount userAccount;


}