package dev.revisia.gateway.security;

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
import java.nio.charset.StandardCharsets;

/**
 * Première barrière : refuse tout de suite (401) une requête sans JWT valide, avant de la router.
 * Le jeton est transmis tel quel au service, qui le vérifie À NOUVEAU (ServiceSecurityFilter, module common) :
 * un service appelé directement sur son port est donc protégé lui aussi.
 */
// [EXPLICATION] FILTRE JWT DE LA GATEWAY (1re barrière). Il s'exécute pour CHAQUE requête qui arrive sur le
// port 8080.
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private final SecretKey key;

    public JwtAuthenticationFilter(@Value("${revisia.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** Routes accessibles sans être connecté. */
    // [EXPLICATION] Routes qui ne demandent pas d'être connecté : connexion, inscription, images.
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
        // [EXPLICATION] On lit l'en-tête « Authorization: Bearer <jeton> » envoyé par le frontend (auth.ts).
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return reject(exchange, "Authentification requise.");
        }
        try {
            // [EXPLICATION] Vérifie la signature et l'expiration du jeton. S'il est faux ou expiré :
            // exception, donc 401.
            Jwts.parser().verifyWith(key).build().parseSignedClaims(header.substring(7));
        } catch (JwtException | IllegalArgumentException e) {
            return reject(exchange, "Session invalide ou expirée. Reconnectez-vous.");
        }
        // [EXPLICATION] Jeton valide : la requête continue vers le service (qui revérifiera le jeton).
        return chain.filter(exchange); // l'en-tête Authorization est transmis au service
    }

    private Mono<Void> reject(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        String body = "{\"title\":\"Unauthorized\",\"status\":401,\"detail\":\"" + message + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    /** Avant le routage vers le service (Integer.MAX_VALUE). */
    @Override
    // [EXPLICATION] Ordre du filtre : il passe avant le routage vers le service.
    public int getOrder() {
        return 1_000;
    }
}
