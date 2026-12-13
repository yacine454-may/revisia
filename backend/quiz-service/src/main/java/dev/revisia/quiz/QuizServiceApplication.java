package dev.revisia.quiz;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * [BACKEND - service métier] quiz-service : cœur du workflow « l'IA propose, l'enseignant décide ».
 * GENERATING (IA en arrière-plan) → DRAFT (relecture) → PUBLISHED (visible par les étudiants), ou FAILED.
 * Base : quizdb. REST /api/quizzes/**, GraphQL /graphql, SSE /api/quizzes/events, gRPC :9093.
 */
// [EXPLICATION] QUIZ-SERVICE (port 8083, gRPC 9093, base quizdb) : le CŒUR de l'application.
// Il gère la vie d'un quiz : GENERATING (l'IA travaille) → DRAFT (l'enseignant relit) → PUBLISHED (visible
// par les étudiants), ou FAILED.
// Il parle 4 « langues » : REST (/api/quizzes), GraphQL (/graphql), SSE (notifications) et gRPC (port 9093).
@SpringBootApplication
// [EXPLICATION] @EnableAsync : autorise les méthodes @Async à tourner en arrière-plan (la génération IA).
@EnableAsync        // génération IA en arrière-plan (@Async)
@EnableScheduling   // battement de cœur des flux SSE
public class QuizServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuizServiceApplication.class, args);
    }
}
