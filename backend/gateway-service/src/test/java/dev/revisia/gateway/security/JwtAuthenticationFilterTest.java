package dev.revisia.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import static org.assertj.core.api.Assertions.assertThat;

// [EXPLICATION] TEST UNITAIRE : vérifie quelles routes sont publiques et lesquelles demandent un JWT.
class JwtAuthenticationFilterTest {

    @Test
    void publicRoutes() {
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.POST, "/api/auth/login")).isTrue();
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.GET, "/api/media/covers/x.png")).isTrue();
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.OPTIONS, "/api/quizzes")).isTrue();
    }

    @Test
    void protectedRoutes() {
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.GET, "/api/quizzes")).isFalse();
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.POST, "/api/media/covers")).isFalse();
        assertThat(JwtAuthenticationFilter.isPublic(HttpMethod.POST, "/graphql")).isFalse();
    }
}
