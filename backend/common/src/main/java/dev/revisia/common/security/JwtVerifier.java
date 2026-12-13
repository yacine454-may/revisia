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
// [EXPLICATION] VÉRIFIE un JWT (il ne le crée pas : c'est JwtService dans user-service qui le crée).
// Utilisé par chaque service métier. Si la signature est fausse ou si le jeton a expiré, verify() renvoie
// null.
public class JwtVerifier {

    private final SecretKey key;

    public JwtVerifier(String secret) {
        // [EXPLICATION] Clé HMAC-SHA construite à partir du secret partagé : la même clé que celle qui a
        // signé le jeton.
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** En-tête "Authorization: Bearer ..." → utilisateur, ou null si absent, invalide ou expiré. */
    public CurrentUser verify(String authorizationHeader) {
        // [EXPLICATION] L'en-tête doit avoir la forme « Authorization: Bearer <jeton> ».
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) return null;
        try {
            // [EXPLICATION] Vérifie la signature ET la date d'expiration, puis lit le contenu (claims) du
            // jeton.
            Claims claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(authorizationHeader.substring(7))
                    .getPayload();
            String name = claims.get("name", String.class);
            // [EXPLICATION] subject = id de l'utilisateur ; on lit aussi les claims "role" et "name".
            return new CurrentUser(Long.parseLong(claims.getSubject()), claims.get("role", String.class), name == null ? "" : name);
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
