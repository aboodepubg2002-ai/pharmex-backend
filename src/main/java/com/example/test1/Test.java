package com.example.test1;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;

import lombok.AllArgsConstructor;

@AllArgsConstructor 
@RestController 
@RequestMapping ("/api/users")
public class Test {
    private final UserAccountRepository userAccountRepository;
    
    @GetMapping 
    public List<UserAccount> getUsers(){
        return userAccountRepository.findAll();
    }
}
