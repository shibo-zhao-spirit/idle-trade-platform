package com.campus.trade.security;

import io.jsonwebtoken.Jwts; import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey; import java.nio.charset.StandardCharsets; import java.time.Instant; import java.util.Date;
import org.springframework.beans.factory.annotation.Value; import org.springframework.stereotype.Component;

@Component
public class JwtService {
    private final SecretKey key; private final long ttl;
    public JwtService(@Value("${app.jwt.secret}") String secret, @Value("${app.jwt.ttl-seconds}") long ttl) {
        byte[] bytes=secret.getBytes(StandardCharsets.UTF_8); if(bytes.length<32) throw new IllegalArgumentException("JWT secret must contain at least 32 bytes");
        this.key=Keys.hmacShaKeyFor(bytes); this.ttl=ttl;
    }
    public String issue(long userId) { Instant now=Instant.now(); return Jwts.builder().subject(Long.toString(userId)).issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(ttl))).signWith(key).compact(); }
    public Long parse(String token) { return Long.valueOf(Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().getSubject()); }
}
