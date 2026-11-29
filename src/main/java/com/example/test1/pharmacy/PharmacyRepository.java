package com.example.test1.pharmacy;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import com.example.test1.userAccount.UserAccount;


@Repository 
public interface PharmacyRepository extends  JpaRepository<Pharmacy ,UUID>{
    Pharmacy findByUserAccount(UserAccount userAccount);
}
