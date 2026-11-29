package com.example.test1.security;

import java.security.Key;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Base64.Decoder;
import java.util.function.Function;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@Component 
public class JwtHelper {

    @Value ("${jwt.secret}")
    private String JWT_SECRET ;

    public String extractEmail(String token){
        return extractClaims(token, Claims :: getSubject);
    }

    public boolean isTokenValid(
        String token,
        UserDetails userDetails
) {
    if (userDetails == null) {
        return false;
    }

    try {
        Claims claims = extractClaims(token, c -> c);

        String username = claims.getSubject();
        Date expiration = claims.getExpiration();

        return username != null
                && username.equals(userDetails.getUsername())
                && expiration != null
                && expiration.after(new Date())
                && userDetails.isEnabled()
                && userDetails.isAccountNonLocked()
                && userDetails.isAccountNonExpired()
                && userDetails.isCredentialsNonExpired();

    } catch (JwtException | IllegalArgumentException e) {
        return false;
    }
    }
    
public String generateToken(UserDetails userDetails){
    return this.generateToken(new HashMap<>() ,userDetails);
}

public String generateToken(Map<String , Object> extraClaims , UserDetails userDetails){
    return Jwts
        .builder()
        .issuedAt(new Date(System.currentTimeMillis()))
        .subject(userDetails.getUsername())
        .claims(extraClaims)
        .expiration(new Date(System.currentTimeMillis() + 1000 * 60 * 60 * 24 * 14))
        .signWith(getSignInKey())
        .compact();

}

    private <T> T extractClaims(String token , Function<Claims, T> rs) {
    Claims claims = Jwts.parser()
            .verifyWith(getSignInKey())
            .build()
            .parseSignedClaims(token)
            .getPayload();

    return rs.apply(claims);
    }


    private SecretKey getSignInKey(){
        byte [] keyBytes = Decoders.BASE64.decode(JWT_SECRET);
        return  Keys.hmacShaKeyFor(keyBytes);
    } 

}
