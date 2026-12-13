package dev.revisia.configserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Serveur de configuration centralisée.
 * Il lit les fichiers YAML du dossier config-repo/ (src/main/resources/config-repo) et les sert aux autres microservices :
 * GET http://localhost:8888/{nom-du-service}/{profil}, par ex. /user-service/dev
 */
// [EXPLICATION] CONFIG-SERVICE (port 8888) : lancé EN PREMIER. Il donne leur configuration aux autres
// services.
// Au démarrage, chaque service lui demande ses réglages (port, base de données, secrets...).
@SpringBootApplication
// [EXPLICATION] Cette seule annotation transforme l'application en serveur de configuration Spring Cloud
// Config.
@EnableConfigServer
public class ConfigServerApplication {

    // [EXPLICATION] Point de départ du programme Java : démarre Spring Boot.
    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
