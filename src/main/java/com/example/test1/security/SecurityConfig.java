package com.example.test1.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.example.test1.account.approval.AccountApprovalFilter;
import com.example.test1.admin.pharmacies.AdminPharmacyAccountRepository;
import com.example.test1.admin.pharmacies.PharmacyApprovalFilter;
import com.example.test1.userAccount.UserAccountRepository;

import jakarta.servlet.DispatcherType;
import lombok.AllArgsConstructor;

@Configuration 
@EnableWebSecurity 
@EnableMethodSecurity 
@AllArgsConstructor 
public class SecurityConfig {
    private final UserDetailsServiceImpl userDetailsServiceImpl;
    private final JwtAuthFilter jwtAuthFilter;
    private final AdminPharmacyAccountRepository adminPharmacyAccounts;
    private final UserAccountRepository accountApprovalUsers;




    @Bean 
    PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    @Bean 
    SecurityFilterChain securityFilterChain(HttpSecurity http){
        http
            .csrf(cs -> cs.disable())
            .cors(co -> co.disable())
            .authorizeHttpRequests(auth -> {
                auth
                .dispatcherTypeMatchers(DispatcherType.ERROR)
                .permitAll()
                .requestMatchers(
                    HttpMethod.POST ,  
                     "/api/auth/signup" , 
                    "/api/auth/verify-email" ,
                    "/api/auth/login" ,
                    "/api/uploads/signup" ,
                    "/api/auth/resend-verification-code" ,
                    "/api/auth/verify-reset-code" ,
                    "/api/auth/forgot-password",
                    "/api/auth/resend-reset-code",
                    "/api/auth/reset-password"
                    ).permitAll()
                    .requestMatchers(HttpMethod.POST , "/api/orders")
                    .hasRole("PHARMACY")
                    .requestMatchers(HttpMethod.POST , "/api/products")
                    .hasAnyRole("ADMIN" , "WAREHOUSE")
                    .requestMatchers(HttpMethod.GET , "/api/products/{id}" , "/api/products")
                    .hasRole("ADMIN")
                    // Legacy POST accepted a client-supplied warehouse ID: blocked for EVERYONE.
                    .requestMatchers(HttpMethod.POST, "/api/warehousesproducts")
                    .denyAll()
                    .requestMatchers(HttpMethod.GET, "/api/warehousesproducts/warehouseid/{id}")
                    .hasAnyRole("WAREHOUSE", "PHARMACY", "ADMIN")
                    .requestMatchers(HttpMethod.GET , "/api/warehousesproducts/{id}" , "/api/warehousesproducts")
                    .hasAnyRole("WAREHOUSE" , "PHARMACY" , "ADMIN")
                    .requestMatchers(HttpMethod.GET , "/api/warehouses")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.GET , "/api/warehouses/{id}")
                    .hasAnyRole("ADMIN" , "WAREHOUSE")
                    .requestMatchers(HttpMethod.GET , "/api/auth/me/{email}")
                    .hasAnyRole("WAREHOUSE" , "PHARMACY")
                    .requestMatchers(HttpMethod.POST , "/api/categories")
                    .hasAnyRole("ADMIN" , "WAREHOUSE")
                    .requestMatchers(HttpMethod.GET , "/api/categories")
                    .hasAnyRole("WAREHOUSE" , "PHARMACY" , "ADMIN")
                    .requestMatchers(HttpMethod.GET,"/api/pharmacy/home")
                    .hasRole("PHARMACY")
                    .requestMatchers(HttpMethod.GET , "/api/pharmacy/warehouse-products/{warehouseProductId}")
                    .hasAnyRole("PHARMACY" , "WAREHOUSE")
                    .requestMatchers(HttpMethod.POST , "/api/pharmacy/orders")
                    .hasRole("PHARMACY")
                    .requestMatchers(HttpMethod.GET , "/api/pharmacy/orders")
                    .hasAnyRole("WAREHOUSE" , "PHARMACY")
                    .requestMatchers(HttpMethod.GET , "/api/warehouse/home")
                    .hasRole("WAREHOUSE")
                    .requestMatchers("/api/warehouse/inventory", "/api/warehouse/inventory/**")
                    .hasRole("WAREHOUSE")
                    .requestMatchers(HttpMethod.GET, "/api/warehouse/offers")
                    .hasRole("WAREHOUSE")
                    .requestMatchers( HttpMethod.POST, "/api/warehouse/offers")
                    .hasRole("WAREHOUSE")
                    .requestMatchers(HttpMethod.PATCH ,  "/api/warehouse/offers/{id}" , "/api/warehouse/offers/{id}/deactivate")
                    .hasRole("WAREHOUSE")
                    .requestMatchers("/api/warehouse/imports" , "/api/warehouse/imports/**")
                    .hasRole("WAREHOUSE")
                    .requestMatchers("/api/admin/catalog" , "/api/admin/catalog/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/api/notifications" , "/api/notifications/**")
                    .hasAnyRole("PHARMACY", "WAREHOUSE")
                    .requestMatchers("/api/profile", "/api/profile/**")
                    .hasAnyRole("PHARMACY", "WAREHOUSE")
                    .requestMatchers("/api/admin/dashboard","/api/admin/dashboard/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/admin", "/admin/**", "/warehouse", "/warehouse/**")
                    .permitAll()
                    .requestMatchers("/api/admin/pharmacies", "/api/admin/pharmacies/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.GET, "/api/account/approval-status")
                    .hasAnyRole("PHARMACY", "WAREHOUSE")
                    .requestMatchers("/api/admin/warehouse-approvals", "/api/admin/warehouse-approvals/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.GET,"/api/admin/verification-images/**")
                    .hasRole("ADMIN")
                    .requestMatchers("/api/admin/warehouses/**")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated();
            })
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(new AccountApprovalFilter(accountApprovalUsers), JwtAuthFilter.class)
            .authenticationManager(authenticationManager(http));



            return http.build();


    }

    @Bean 
    AuthenticationManager authenticationManager(HttpSecurity http){
        var authBuilder = http.getSharedObject(AuthenticationManagerBuilder.class);
        authBuilder.userDetailsService(userDetailsServiceImpl).passwordEncoder(passwordEncoder());
        return authBuilder.build();
    }
    
}
