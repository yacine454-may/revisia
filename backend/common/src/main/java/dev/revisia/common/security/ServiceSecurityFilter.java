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
// [EXPLICATION] FILTRE DE SÉCURITÉ de chaque service métier (2e barrière, après la gateway).
// Il s'exécute avant chaque requête : il refuse ou laisse passer, puis le contrôleur est appelé.
public class ServiceSecurityFilter extends OncePerRequestFilter {

    // [EXPLICATION] Nom de l'en-tête secret que les services s'envoient entre eux pour les routes
    // /internal/**.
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
        // [EXPLICATION] Chemin demandé, ex. /api/quizzes/mine.
        String path = request.getRequestURI();
        // [EXPLICATION] Cas 1 : route INTERNE (service → service). Il faut le bon secret X-Internal-Token,
        // sinon 403.
        if (path.startsWith("/internal/")) {
            if (!internalSecret.equals(request.getHeader(INTERNAL_TOKEN_HEADER))) {
                reject(response, HttpServletResponse.SC_FORBIDDEN, "Route interne : réservée aux services de RévisIA.");
                return;
            }
        // [EXPLICATION] Cas 2 : route protégée. Il faut un JWT valide, sinon 401.
        } else if (needsUser(request.getMethod(), path)) {
            CurrentUser user = jwt.verify(request.getHeader("Authorization"));
            if (user == null) {
                reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Session invalide ou expirée. Reconnectez-vous.");
                return;
            }
            // [EXPLICATION] On range l'utilisateur dans la requête : le contrôleur le recevra en paramètre
            // CurrentUser.
            request.setAttribute(USER_ATTRIBUTE, user);
        }
        // [EXPLICATION] Tout est bon : on passe la main à la suite (le contrôleur).
        chain.doFilter(request, response);
    }

    /** Routes qui exigent un utilisateur connecté. Le reste (actuator, console H2 locale, page GraphiQL) est libre. */
    // [EXPLICATION] Liste des routes PUBLIQUES (sans connexion) : connexion/inscription et images.
    static boolean needsUser(String method, String path) {
        if ("OPTIONS".equals(method)) return false;                       // pré-requête CORS
        if (path.startsWith("/api/auth/")) return false;                   // connexion, inscription
        if ("GET".equals(method) && path.startsWith("/api/media/")) return false; // images (balises img)
        return path.startsWith("/api/") || path.startsWith("/graphql");
    }

    // [EXPLICATION] Écrit la réponse d'erreur en JSON (401 ou 403) et arrête la requête.
    private static void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":" + status + ",\"detail\":\"" + message + "\"}");
    }
}
