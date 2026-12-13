package dev.revisia.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Passerelle d'API : seul point d'entrée pour le frontend (http://localhost:8080).
 * - routage vers les microservices via Eureka (routes déclarées dans config-repo/gateway-service.yml) ;
 * - CORS pour le frontend Angular (http://localhost:4200) ;
 * - vérification du JWT et transmission de l'identité (filtre ajouté en Phase 2).
 */
// [EXPLICATION] GATEWAY-SERVICE (port 8080) : la PORTE D'ENTRÉE unique du backend.
// Le frontend n'appelle que la gateway ; elle vérifie le JWT puis transmet la requête au bon service.
// Les routes (/api/quizzes → quiz-service...) sont dans config-repo/gateway-service.yml.
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
