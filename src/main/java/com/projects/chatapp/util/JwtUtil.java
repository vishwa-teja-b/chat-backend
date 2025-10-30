package com.projects.chatapp.util;

import com.projects.chatapp.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    @Value("${jwt.secret.key}")
    private String secretKey;

    private SecretKey getSigningKey(){
        return Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
    }

    private Claims extractAllClaims(String jwtToken){
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(jwtToken)
                .getPayload();
    }

    public String extractUsername(String token){
        Claims allClaims = extractAllClaims(token);
        return allClaims.getSubject();
    }

    public Date extractExpiration(String token){
        return extractAllClaims(token).getExpiration();
    }

    private boolean isTokenExpired(String token){
        return extractExpiration(token).before(new Date());
    }

    public String generateAccessToken(User user){
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("userId", user.getUsername())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 1000 * 60)) // 1 hour
                .signWith(getSigningKey())
                .compact();
    }

    // public String generateRefreshToken(User user){
    //     return Jwts.builder()
    //             .subject(user.getUsername())
    //             .issuedAt(new Date())
    //             .expiration(new Date(System.currentTimeMillis() + 1000 * 60 * 60 * 24 * 7)) // 7 days
    //             .signWith(getSigningKey())
    //             .compact();
    // }

    public String generateRefreshToken(User user){
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("userId", user.getUsername())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 1000*60*60*24*21))   // 21 days
                .signWith(getSigningKey())
                .compact();
    }

    public Boolean validateToken(String token){
        return !isTokenExpired(token);
    }
}
