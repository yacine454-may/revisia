package dev.revisia.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Service IA de RévisIA : génération de quiz et explications via OpenAI.
 * Sans état (aucune base de données), joignable via la gateway sur /api/ai/**.
 */
// [EXPLICATION] AI-SERVICE (port 8084) : l'INTELLIGENCE ARTIFICIELLE. PAS de base de données (service « sans
// état »).
// Deux fonctions : 1) générer un quiz à partir du texte d'un cours (appelé par quiz-service) ;
// 2) expliquer une question à l'étudiant, mot après mot (page Résultat).
// Il utilise Spring AI pour parler au modèle (Groq openai/gpt-oss-120b, ou le faux modèle MockChatModel en
// mode -Mock).
@SpringBootApplication
@ConfigurationPropertiesScan
public class AiServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiServiceApplication.class, args);
    }
}
