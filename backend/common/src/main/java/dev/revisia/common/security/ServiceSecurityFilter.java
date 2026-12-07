package dev.revisia.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Sécurité de CHAQUE service (et pas seulement de la gateway) :
 * - /internal/** : réservé aux autres services, qui envoient l'en-tête X-Internal-Token (secret partagé) ;
 * - /api/** et /graphql : JWT obligatoire, vérifié ici ; l'utilisateur est rangé dans la requête pour CurrentUser ;
 * - routes publiques : connexion / inscription, images (GET /api/media/**).
 * Ainsi, appeler un service directement sur son port (8081 à 8085) ne permet ni d'usurper un utilisateur
 * ni d'utiliser les routes internes.
 */
public class ServiceSecurityFilter extends OncePerRequestFilter {

    public static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";
    static final String USER_ATTRIBUTE = CurrentUser.class.getName();

    private final JwtVerifier jwt;
    private final String internalSecret;

    public ServiceSecurityFilter(JwtVerifier jwt, String internalSecret) {
        this.jwt = jwt;
        this.internalSecret = internalSecret;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path.startsWith("/internal/")) {
            if (!internalSecret.equals(request.getHeader(INTERNAL_TOKEN_HEADER))) {
                reject(response, HttpServletResponse.SC_FORBIDDEN, "Route interne : réservée aux services de RévisIA.");
                return;
            }
        } else if (needsUser(request.getMethod(), path)) {
            CurrentUser user = jwt.verify(request.getHeader("Authorization"));
            if (user == null) {
                reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Session invalide ou expirée. Reconnectez-vous.");
                return;
            }
            request.setAttribute(USER_ATTRIBUTE, user);
        }
        chain.doFilter(request, response);
    }

    /** Routes qui exigent un utilisateur connecté. Le reste (actuator, console H2 locale, page GraphiQL) est libre. */
    static boolean needsUser(String method, String path) {
        if ("OPTIONS".equals(method)) return false;                       // pré-requête CORS
        if (path.startsWith("/api/auth/")) return false;                   // connexion, inscription
        if ("GET".equals(method) && path.startsWith("/api/media/")) return false; // images (balises img)
        return path.startsWith("/api/") || path.startsWith("/graphql");
    }

    private static void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":" + status + ",\"detail\":\"" + message + "\"}");
    }
}
