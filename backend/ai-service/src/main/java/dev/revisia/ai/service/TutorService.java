package dev.revisia.ai.service;

import dev.revisia.ai.dto.ExplainRequest;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

/** Explications pas à pas pour les étudiants. */
@Service
public class TutorService {

    private final ChatClient chatClient;
    private final TextLimiter textLimiter;

    public TutorService(ChatClient chatClient, TextLimiter textLimiter) {
        this.chatClient = chatClient;
        this.textLimiter = textLimiter;
    }

    /** Explication diffusée morceau par morceau (tokens) pour un affichage progressif. */
    public Flux<String> explain(ExplainRequest request) {
        StringBuilder prompt = new StringBuilder()
                .append("Explique de façon pédagogique et progressive, en ").append(request.language())
                .append(", avec un exemple si utile, en quelques paragraphes courts.")
                .append(" Réponds en texte simple, sans Markdown (pas d'astérisques, de titres ni d'émojis) :\n")
                .append(request.question().strip());
        if (request.context() != null && !request.context().isBlank()) {
            prompt.append("\n\nAppuie-toi sur cet extrait de cours :\n<<<\n")
                    .append(textLimiter.limit(request.context()))
                    .append("\n>>>");
        }
        return chatClient.prompt().user(prompt.toString()).stream().content();
    }
}
