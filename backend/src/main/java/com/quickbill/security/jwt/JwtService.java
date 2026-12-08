package com.quickbill.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;

import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;

import java.util.function.Function;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

   @Value("${jwt.secret}")
private String secretKey;
    private static final int MIN_SECRET_BYTES = 32;

@Value("${jwt.expiration}")
private long expirationTime;
    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.expiration}")
    private long expirationTime;

    private SecretKey signingKey;

    @PostConstruct
    void init() {
        byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "jwt.secret must be at least 32 bytes for HS256");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(String email, String role) {

        Date now = new Date();
        return Jwts.builder()

                // subject
                .setSubject(email)

                // custom claim
                .claim("role", role)

                // issued time
                .setIssuedAt(new Date())

                // expiration
                .setExpiration(
                        new Date(System.currentTimeMillis()
                                + expirationTime)
                )

                // signature
                .signWith(
                        SignatureAlgorithm.HS256,
                        secretKey
                )

                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + expirationTime))
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }
    public  Claims extractAllClaims(String token) {

    return Jwts.parser()
    public Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

            .setSigningKey(secretKey)
    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

            .parseClaimsJws(token)
    public Date extractExpiration(String token) {
        return extractAllClaims(token).getExpiration();
    }

            .getBody();
    public boolean validateToken(String token, String email) {
        Claims claims = extractAllClaims(token);
        String subject = claims.getSubject();
        Date expiration = claims.getExpiration();
        return subject != null
                && subject.equals(email)
                && expiration != null
                && expiration.after(new Date());
    }
}
public String extractUsername(String token) {

    return extractAllClaims(token)
            .getSubject();
}
public Date extractExpiration(String token) {

    return extractAllClaims(token)
            .getExpiration();
}
private boolean isTokenExpired(String token) {

    return extractExpiration(token)
            .before(new Date());
}
public boolean validateToken(String token, String email) {

    final String extractedEmail = extractUsername(token);

    return extractedEmail.equals(email)
            && !isTokenExpired(token);
}
}