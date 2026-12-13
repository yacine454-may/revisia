package dev.revisia.common.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

// [EXPLICATION] TEST UNITAIRE (dossier src/test) : lancé par Maven avec « mvnw test », il ne fait pas partie
// de l'application.
// Il vérifie que le filtre de sécurité refuse bien les requêtes sans JWT et les routes internes sans secret.
class ServiceSecurityFilterTest {

    private static final String SECRET = "un-secret-de-test-assez-long-pour-hmac-0123456789";
    private final ServiceSecurityFilter filter = new ServiceSecurityFilter(new JwtVerifier(SECRET), "interne");

    private static String token(String role) {
        return Jwts.builder().subject("7").claim("role", role).claim("name", "Prof Test")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private MockHttpServletResponse call(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void publicRoutesNeedNoUser() {
        assertThat(ServiceSecurityFilter.needsUser("POST", "/api/auth/login")).isFalse();
        assertThat(ServiceSecurityFilter.needsUser("GET", "/api/media/covers/a.png")).isFalse();
        assertThat(ServiceSecurityFilter.needsUser("GET", "/actuator/health")).isFalse();
        assertThat(ServiceSecurityFilter.needsUser("GET", "/api/quizzes/mine")).isTrue();
        assertThat(ServiceSecurityFilter.needsUser("POST", "/graphql")).isTrue();
    }

    @Test
    // [EXPLICATION] Un pirate qui appelle le service directement avec de faux en-têtes X-User-Id est refusé
    // (401).
    void directCallWithoutTokenIsRejectedEvenWithForgedHeaders() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/quizzes/mine");
        request.addHeader("X-User-Id", "1");          // l'ancienne méthode d'usurpation ne marche plus
        request.addHeader("X-User-Role", "TEACHER");
        assertThat(call(request).getStatus()).isEqualTo(401);
    }

    @Test
    void validTokenGivesTheCurrentUser() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/quizzes/mine");
        request.addHeader("Authorization", "Bearer " + token("TEACHER"));
        assertThat(call(request).getStatus()).isEqualTo(200);
        assertThat(request.getAttribute(ServiceSecurityFilter.USER_ATTRIBUTE)).isEqualTo(new CurrentUser(7, "TEACHER", "Prof Test"));
    }

    @Test
    void internalRoutesNeedTheInternalSecret() throws Exception {
        assertThat(call(new MockHttpServletRequest("GET", "/internal/courses/1/text")).getStatus()).isEqualTo(403);
        MockHttpServletRequest ok = new MockHttpServletRequest("GET", "/internal/courses/1/text");
        ok.addHeader(ServiceSecurityFilter.INTERNAL_TOKEN_HEADER, "interne");
        assertThat(call(ok).getStatus()).isEqualTo(200);
    }
}
