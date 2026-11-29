package com.example.test1.warehouse;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.test1.userAccount.UserAccount;

@Repository
public interface WarehouseRepository extends JpaRepository<Warehouse , UUID>{
    Warehouse findByUserAccount(UserAccount userAccount);
}
