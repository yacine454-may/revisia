package dev.revisia.ai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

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
    ChatClient chatClient(ChatClient.Builder builder) {
        return builder.defaultSystem(SYSTEM_PROMPT).build();
    }
}
