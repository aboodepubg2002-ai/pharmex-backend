package com.example.test1.utils;

import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;

import lombok.AllArgsConstructor;

@Component 
@AllArgsConstructor 
public class UtilsSecurity {
    private final UserAccountRepository userAccountRepository;


    public boolean isOwner(UUID id){
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        final UserDetails userDetails = (UserDetails) authentication.getPrincipal();
      
        return userAccountRepository.isOwner(id, userDetails.getUsername());
    }

    public boolean isOwnerPharmacy(UUID id){
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        final UserDetails userDetails = (UserDetails) authentication.getPrincipal();

        return userAccountRepository.isOwnerPharmacy(id, userDetails.getUsername());
    }

   public boolean isOwnerUser(String email) {
    Authentication authentication =
            SecurityContextHolder.getContext().getAuthentication();

    if (authentication == null
            || !authentication.isAuthenticated()
            || !(authentication.getPrincipal() instanceof UserDetails userDetails)) {
        return false;
    }

    return userDetails.getUsername().equals(email);
}
}
