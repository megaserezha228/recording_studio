package com.studio.api.security;

import java.time.*;
import java.util.*;
import javax.crypto.SecretKey;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.studio.api.dto.Accounts.Profile;

@Component
public class JwtTokens {
    private final SecretKey key;
    private final String issuer;
    private final int minutes;
    public JwtTokens(@Value("${app.secret}") String secret, @Value("${app.issuer}") String issuer,
            @Value("${app.minutes}") int minutes) {
        key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        this.issuer = issuer;
        this.minutes = minutes;
    }
    public String issue(Profile user) {
        Instant now = Instant.now();
        return Jwts.builder().issuer(issuer).subject(user.id().toString())
                .claim("generation", user.generation()).issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(minutes * 60L))).signWith(key).compact();
    }
    public Claims read(String token) {
        return Jwts.parser().verifyWith(key).requireIssuer(issuer).build().parseSignedClaims(token)
                .getPayload();
    }
}
