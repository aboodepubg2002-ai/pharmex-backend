package com.example.test1.userAccount;


import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.example.test1.security.auth.Roles;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "user_account")
@NoArgsConstructor
@AllArgsConstructor
@Setter
@Getter
@Builder
public class UserAccount implements UserDetails{
    @Id
    @GeneratedValue(generator = "UUID")
    @UuidGenerator
    private UUID id;

    @Column(name = "username" , unique = true , nullable = false , length = 250)
    private String email;

    @Column(name = "password" , nullable = false , length = 255)
    private String password;

    @Enumerated (EnumType.STRING)
    private Roles role ;

    @Enumerated(EnumType.STRING)
    private VerificationStatus status;

    @Column(nullable = false)
    private boolean emailVerified;

    @Column(length = 255)
    private String verificationCodeHash;

    private Instant verificationCodeExpiresAt;

    @Column(nullable = false)
    private int verificationAttempts;

    @Column(name = "verification_last_sent_at")
    private Instant verificationLastSentAt;

    @Column(name = "password_reset_code_hash", length = 100)
    private String passwordResetCodeHash;

    @Column(name = "password_reset_code_expires_at")
    private Instant passwordResetCodeExpiresAt;

    @Column(name = "password_reset_last_sent_at")
    private Instant passwordResetLastSentAt;

    @Column(name = "password_reset_attempts", nullable = false)
    private int passwordResetAttempts = 0;

    @Column(name = "password_reset_token_hash", length = 64)
    private String passwordResetTokenHash;

    @Column(name = "password_reset_token_expires_at")
    private Instant passwordResetTokenExpiresAt;


    @PrePersist
    public void onCreate(){
        if(status == null){
            status = status.PENDING;
        }
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(
            new SimpleGrantedAuthority("ROLE_" + role.name())
        );
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        if (role == Roles.PHARMACY) {
            return emailVerified && status != null &&
                    "APPROVED".equals(status.name());
        }
        // حسابات الأدمن والمستودعات: نترك سلوكها القديم حتى ننفذ صفحة إدارة المستودعات
        return emailVerified;
    }


    

    
}
