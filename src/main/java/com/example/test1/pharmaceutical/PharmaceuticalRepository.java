package com.example.test1.pharmaceutical;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PharmaceuticalRepository extends JpaRepository<Pharmaceutical , UUID>{

}
