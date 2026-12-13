package dev.revisia.ai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// [EXPLICATION] Configuration de l'IA : crée le ChatClient (l'objet de Spring AI qui envoie les messages au
// modèle).
@Configuration
public class AiConfig {

    // [EXPLICATION] PROMPT SYSTÈME = les consignes générales données à l'IA avant chaque demande :
    // son rôle (assistant pédagogique), rester fidèle au cours, être clair, répondre en français.
    // Pour AMÉLIORER l'IA, on peut enrichir ces règles.
    static final String SYSTEM_PROMPT = """
            Tu es l'assistant pédagogique de RévisIA, une plateforme de révision.
            Tu aides des étudiants à apprendre leurs cours.
            Règles :
            - Tu t'appuies uniquement sur le contenu fourni quand un cours est donné ; tu n'inventes pas de faits.
            - Tu es clair, précis et bienveillant.
            - Tu réponds dans la langue demandée (français par défaut).
            """;

    /** ChatClient partagé, branché sur le modèle OpenAI configuré par Spring AI (spring.ai.openai.*). */
    @Bean
    // [EXPLICATION] Le ChatClient partagé, avec le prompt système déjà ajouté.
    ChatClient chatClient(ChatClient.Builder builder) {
        return builder.defaultSystem(SYSTEM_PROMPT).build();
    }
}
