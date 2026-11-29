package com.example.test1.userAccount;


import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.test1.security.auth.Roles;

import jakarta.persistence.LockModeType;

@Repository
public interface UserAccountRepository extends JpaRepository<UserAccount ,UUID>{
    Optional<UserAccount> findByEmail(String email);
    boolean existsByRole(Roles role);

    boolean existsByEmail(String email);

   @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.email = :email")
    Optional<UserAccount> findByEmailForVerification(
        @Param("email") String email
    );

    @Query ("""
        SELECT COUNT(w) > 0 FROM Warehouse w WHERE w.id =:id AND w.userAccount.email =:email
        """)
    public  boolean isOwner(@Param ("id") UUID id , @Param ("email") String email);

    @Query ("""
        SELECT COUNT(p) > 0 FROM Pharmacy p WHERE p.id =:id AND p.userAccount.email =:email
        """)
        public boolean isOwnerPharmacy(@Param ("id") UUID id , @Param ("email") String email);

    @Query ("""
        SELECT COUNT(u) > 0 FROM UserAccount u WHERE u.id =:id AND u.email =:email
        """)  
        public boolean isOwenerUser (@Param ("id") UUID id , @Param ("email") String email);  

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT u FROM UserAccount u WHERE LOWER(u.email) = LOWER(:email)
    """)
        Optional<UserAccount> findByEmailForResend(@Param("email") String email);
        
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT u FROM UserAccount u WHERE LOWER(u.email) = LOWER(:email)
    """)
        Optional<UserAccount> findForPasswordReset(@Param("email") String email);
}
