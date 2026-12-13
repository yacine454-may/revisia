package dev.revisia.user.security;

import dev.revisia.user.domain.AppUser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Émet les JWT signés HMAC-SHA256. La gateway vérifie la signature avec le MÊME secret
 * (revisia.jwt.secret, défini une seule fois dans config-repo/application.yml).
 * Contenu : sub = id utilisateur, role, name.
 */
// [EXPLICATION] CRÉATION DU JWT : c'est ICI que le jeton est fabriqué, à la connexion.
// Ensuite la gateway et chaque service le VÉRIFIENT (JwtAuthenticationFilter, JwtVerifier) avec le même
// secret.
@Service
public class JwtService {

    private final SecretKey key;
    private final Duration validity;

    // [EXPLICATION] Le secret et la durée (8 h) viennent de config-repo/application.yml.
    public JwtService(@Value("${revisia.jwt.secret}") String secret,
                      @Value("${revisia.jwt.validity-hours:8}") long validityHours) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.validity = Duration.ofHours(validityHours);
    }

    // [EXPLICATION] Construit le jeton : sub = id, role, name, date de création, date d'expiration,
    // puis le SIGNE avec la clé secrète (algorithme HS256). Sans le secret, impossible de fabriquer un faux
    // jeton.
    public String createToken(AppUser user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("role", user.getRole().name())
                .claim("name", user.getName())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(validity)))
                .signWith(key)
                .compact();
    }

    public long validitySeconds() {
        return validity.toSeconds();
    }
}
