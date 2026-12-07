package dev.revisia.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Vérifie un JWT émis par user-service (signature HMAC + expiration) avec le secret partagé revisia.jwt.secret.
 * Chaque service vérifie lui-même le jeton : un appel direct sur son port, sans passer par la gateway, est donc refusé.
 */
public class JwtVerifier {

    private final SecretKey key;

    public JwtVerifier(String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** En-tête "Authorization: Bearer ..." → utilisateur, ou null si absent, invalide ou expiré. */
    public CurrentUser verify(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) return null;
        try {
            Claims claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(authorizationHeader.substring(7))
                    .getPayload();
            String name = claims.get("name", String.class);
            return new CurrentUser(Long.parseLong(claims.getSubject()), claims.get("role", String.class), name == null ? "" : name);
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
