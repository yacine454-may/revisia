package dev.revisia.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Vérifie le JWT de chaque requête (sauf routes publiques) puis transmet l'identité aux services
 * par les en-têtes X-User-Id / X-User-Role / X-User-Name. Les services font confiance à ces en-têtes :
 * c'est pour cela que la gateway supprime d'abord ceux envoyés par le client (default-filters).
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private final SecretKey key;

    public JwtAuthenticationFilter(@Value("${revisia.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** Routes accessibles sans être connecté. */
    static boolean isPublic(HttpMethod method, String path) {
        if (HttpMethod.OPTIONS.equals(method)) return true;          // pré-requête CORS
        if (path.startsWith("/api/auth/")) return true;               // inscription, connexion
        return HttpMethod.GET.equals(method) && path.startsWith("/api/media/"); // images (balises img)
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        if (isPublic(request.getMethod(), request.getPath().value())) {
            return chain.filter(exchange);
        }

        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return reject(exchange, "Authentification requise.");
        }
        Claims claims;
        try {
            claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(header.substring(7))
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return reject(exchange, "Session invalide ou expirée. Reconnectez-vous.");
        }

        String name = claims.get("name", String.class);
        ServerHttpRequest authenticated = request.mutate()
                .header("X-User-Id", claims.getSubject())
                .header("X-User-Role", claims.get("role", String.class))
                // URL-encodé : les en-têtes HTTP ne supportent pas les accents.
                .header("X-User-Name", URLEncoder.encode(name == null ? "" : name, StandardCharsets.UTF_8))
                .build();
        return chain.filter(exchange.mutate().request(authenticated).build());
    }

    private Mono<Void> reject(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        String body = "{\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"" + message + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    /**
     * APRÈS les default-filters (ordres 1..n) qui suppriment les X-User-* envoyés par le client,
     * sinon ils supprimeraient aussi ceux que l'on ajoute ici ; AVANT l'envoi au service (Integer.MAX_VALUE).
     */
    @Override
    public int getOrder() {
        return 1_000;
    }
}
