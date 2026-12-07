package dev.revisia.course.client;

import dev.revisia.common.error.ApiException;
import dev.revisia.common.security.ServiceSecurityFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** REST interne vers quiz-service (/internal/** : secret interne, non exposé par la gateway). */
@Component
public class QuizClient {

    private final RestClient http;

    public QuizClient(RestClient.Builder loadBalancedBuilder) {
        this.http = loadBalancedBuilder.baseUrl("http://quiz-service").build();
    }

    /** Nombre de quiz (tous statuts) créés à partir d'un cours. */
    public long countQuizzes(long courseId) {
        try {
            Long count = http.get().uri("/internal/quizzes/count?courseId={id}", courseId).retrieve().body(Long.class);
            return count == null ? 0 : count;
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Le service des quiz est indisponible. Réessayez dans un instant.");
        }
    }

    @Configuration
    static class Config {
        /** RestClient "load-balancé" (http://quiz-service résolu via Eureka) qui envoie le secret interne. */
        @Bean
        @LoadBalanced
        RestClient.Builder loadBalancedRestClientBuilder(@Value("${revisia.internal.secret}") String internalSecret) {
            return RestClient.builder().defaultHeader(ServiceSecurityFilter.INTERNAL_TOKEN_HEADER, internalSecret);
        }
    }
}
