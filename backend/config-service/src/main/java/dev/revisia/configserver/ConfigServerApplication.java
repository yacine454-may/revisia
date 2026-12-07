package dev.revisia.configserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Serveur de configuration centralisée.
 * Il lit les fichiers YAML du dossier config-repo/ (src/main/resources/config-repo) et les sert aux autres microservices :
 * GET http://localhost:8888/{nom-du-service}/{profil}, par ex. /user-service/dev
 */
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
