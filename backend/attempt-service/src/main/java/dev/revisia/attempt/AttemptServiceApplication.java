package dev.revisia.attempt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * [BACKEND - service métier] attempt-service : tentatives des étudiants (une seule par quiz),
 * correction via le corrigé gRPC de quiz-service, statistiques du tableau de bord (GraphQL).
 * Base : attemptdb. Via la gateway : /api/attempts/** (REST), /api/stats/graphql (GraphQL).
 */
@SpringBootApplication
public class AttemptServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AttemptServiceApplication.class, args);
    }
}
