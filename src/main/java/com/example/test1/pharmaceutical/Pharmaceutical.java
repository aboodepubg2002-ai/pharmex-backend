package com.example.test1.pharmaceutical;

import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import com.example.test1.userAccount.UserAccount;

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
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class Pharmaceutical {
    @Id
    @GeneratedValue(generator="UUID")
    @UuidGenerator
    private UUID id;

    @Column (name = "full_name" , nullable = false , length = 100)
    private String fullName;


    @Column(name = "phone" , nullable = false , length = 20)
    private String phone;

    @Column(name = "id_card_front_image_url" , nullable = false )
    private String idCardFrontImageUrl;

    @Column(name = "id_card_back_image_url" , nullable = false )
    private String idCardBackImageUrl;

    @Column(name = "certificate_image_url" , nullable = false )
    private String certificateImageUrl ;

    
}
