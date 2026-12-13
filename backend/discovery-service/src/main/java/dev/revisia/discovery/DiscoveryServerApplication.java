package dev.revisia.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * Annuaire Eureka : chaque microservice s'y enregistre au démarrage (nom + adresse).
 * La gateway l'interroge pour résoudre les URI "lb://nom-du-service" et répartir la charge.
 * Tableau de bord : http://localhost:8761
 */
// [EXPLICATION] DISCOVERY-SERVICE = EUREKA (port 8761) : lancé en 2e. C'est l'ANNUAIRE des services.
// Chaque service s'y inscrit (« je suis quiz-service, je suis sur localhost:8083 »).
// La gateway lui demande l'adresse d'un service avant de lui envoyer une requête.
@SpringBootApplication
// [EXPLICATION] Cette annotation fait de l'application un serveur Eureka (on ne l'a pas codé à la main :
// c'est Spring Cloud Netflix).
@EnableEurekaServer
public class DiscoveryServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiscoveryServerApplication.class, args);
    }
}
