package ma.enset.taskslab.config;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import javax.crypto.SecretKey;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    // VULN-09 : la même clé fictive codée en dur signe et vérifie tous les jetons.
    private final SecretKey key = Keys.hmacShaKeyFor(LabJwtSecret.SECRET.getBytes(StandardCharsets.UTF_8));

    public String issue(String username) {
        Instant now = Instant.now();
        return Jwts.builder()
            .subject(username)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plus(1, ChronoUnit.HOURS)))
            .signWith(key, Jwts.SIG.HS256)
            .compact();
    }

    public String verifyAndGetUsername(String token) {
        return Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload()
            .getSubject();
    }
}
