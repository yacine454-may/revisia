package dev.revisia.attempt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * [BACKEND - service métier] attempt-service : tentatives des étudiants (une seule par quiz),
 * correction via le corrigé gRPC de quiz-service, statistiques du tableau de bord (GraphQL).
 * Base : attemptdb. Via la gateway : /api/attempts/** (REST), /api/stats/graphql (GraphQL).
 */
// [EXPLICATION] ATTEMPT-SERVICE (port 8085, base attemptdb) : les TENTATIVES des étudiants.
// Il CORRIGE une tentative (en demandant les bonnes réponses à quiz-service par gRPC), garde la note,
// et calcule les STATISTIQUES du tableau de bord et les bulletins (en GraphQL).
@SpringBootApplication
public class AttemptServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AttemptServiceApplication.class, args);
    }
}
