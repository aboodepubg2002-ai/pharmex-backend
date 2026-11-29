package com.example.test1.security;

import java.util.Optional;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;

import lombok.AllArgsConstructor;

@Service 
@AllArgsConstructor 
public class UserDetailsServiceImpl implements UserDetailsService{
    private final UserAccountRepository userAccountRepository;


    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
      UserAccount account = userAccountRepository.findByEmail(email)
        .orElseThrow(
            () -> new UsernameNotFoundException("user not found" )
        );

        return User.builder()
            .username(account.getEmail())
            .password(account.getPassword())
            .roles(account.getRole().name())
            .build();

    }
    
}
