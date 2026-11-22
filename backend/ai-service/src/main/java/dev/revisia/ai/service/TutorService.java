package dev.revisia.ai.service;

import dev.revisia.ai.dto.ExplainRequest;
import dev.revisia.ai.dto.SummaryRequest;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

/** Résumés de cours et explications pas à pas. */
@Service
public class TutorService {

    private final ChatClient chatClient;
    private final TextLimiter textLimiter;

    public TutorService(ChatClient chatClient, TextLimiter textLimiter) {
        this.chatClient = chatClient;
        this.textLimiter = textLimiter;
    }

    public String summarize(SummaryRequest request) {
        String prompt = """
                Fais une fiche de révision du cours ci-dessous, en %s, au format Markdown :
                les idées clés sous forme de liste, les définitions importantes, puis 3 points à retenir.

                COURS :
                <<<
                %s
                >>>
                """.formatted(request.language(), textLimiter.limit(request.text()));
        return chatClient.prompt().user(prompt).call().content();
    }

    /** Explication diffusée morceau par morceau (tokens) pour un affichage progressif. */
    public Flux<String> explain(ExplainRequest request) {
        StringBuilder prompt = new StringBuilder()
                .append("Explique de façon pédagogique et progressive, en ").append(request.language())
                .append(", avec un exemple si utile :\n").append(request.question().strip());
        if (request.context() != null && !request.context().isBlank()) {
            prompt.append("\n\nAppuie-toi sur cet extrait de cours :\n<<<\n")
                    .append(textLimiter.limit(request.context()))
                    .append("\n>>>");
        }
        return chatClient.prompt().user(prompt.toString()).stream().content();
    }
}
