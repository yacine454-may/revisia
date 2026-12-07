package dev.revisia.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Passerelle d'API : seul point d'entrée pour le frontend (http://localhost:8080).
 * - routage vers les microservices via Eureka (routes déclarées dans config-repo/gateway-service.yml) ;
 * - CORS pour le frontend Angular (http://localhost:4200) ;
 * - vérification du JWT et transmission de l'identité (filtre ajouté en Phase 2).
 */
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
