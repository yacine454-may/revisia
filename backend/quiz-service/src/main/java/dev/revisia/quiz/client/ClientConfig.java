package dev.revisia.quiz.client;

import dev.revisia.common.security.ServiceSecurityFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class ClientConfig {

    /**
     * RestClient "load-balancé" : une URL http://course-service/... est résolue via Eureka.
     * Chaque appel porte le secret interne (les routes /internal/** l'exigent).
     * Délai de lecture long : la génération d'un quiz par l'IA peut prendre une minute.
     */
    @Bean
    @LoadBalanced
    RestClient.Builder loadBalancedRestClientBuilder(@Value("${revisia.internal.secret}") String internalSecret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofMinutes(3));
        return RestClient.builder()
                .requestFactory(factory)
                .defaultHeader(ServiceSecurityFilter.INTERNAL_TOKEN_HEADER, internalSecret);
    }
}
