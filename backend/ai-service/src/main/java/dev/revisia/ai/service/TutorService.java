package dev.revisia.ai.service;

import dev.revisia.ai.dto.ExplainRequest;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

/** Explications pas à pas pour les étudiants. */
// [EXPLICATION] LE TUTEUR : explique une question à l'étudiant (bouton « Expliquer avec l'IA » de la page
// Résultat).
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
        // [EXPLICATION] On construit le prompt : consignes (pédagogique, texte simple) + la question +
        // l'extrait du cours si on l'a.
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
        // [EXPLICATION] .stream() : la réponse arrive en petits morceaux (Flux = flux de données qui arrivent
        // au fil du temps).
        return chatClient.prompt().user(prompt.toString()).stream().content();
    }
}
