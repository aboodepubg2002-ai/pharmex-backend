package com.example.test1.pharmacy;

import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import com.example.test1.pharmaceutical.Pharmaceutical;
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
public class Pharmacy {
    @Id 
    @GeneratedValue (generator = "UUID")
    @UuidGenerator 
    private UUID id;

    @Column (name = "pharmacy_name" , nullable = false)
    private String pharmacyName;

    @Column (nullable = false)
    private String address;

    @Enumerated (EnumType.STRING)
    private Governorate governorate ;

    @Column (name = "license_number" , nullable = false )
    private String licenseNumber;
    
    @OneToOne (fetch = FetchType.LAZY , cascade = CascadeType.ALL)
    @JoinColumn (name = "pharmaceutical_id" , nullable = false)
    private Pharmaceutical pharmaceutical;

    @OneToOne (fetch = FetchType.LAZY , cascade = CascadeType.PERSIST)
    @JoinColumn (name = "user_account_id" , nullable = false , unique = true)
    private UserAccount userAccount;
}
