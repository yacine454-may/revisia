package dev.revisia.ai.web;

import dev.revisia.ai.dto.ExplainRequest;
import dev.revisia.ai.service.TutorService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.Map;

/** API PUBLIQUE de ai-service (via la gateway, /api/ai/**) : explication en streaming pour l'étudiant. */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final TutorService tutorService;

    public AiController(TutorService tutorService) {
        this.tutorService = tutorService;
    }

    /**
     * Explication en streaming SSE : le texte s'affiche mot après mot.
     * Chaque événement "delta" porte un JSON {"text": "..."} (le JSON préserve les espaces en début de morceau),
     * puis un événement "done" clôt le flux ; "error" si le modèle est indisponible.
     */
    @PostMapping(value = "/explain", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Map<String, String>>> explain(@Valid @RequestBody ExplainRequest request) {
        return tutorService.explain(request)
                .map(token -> ServerSentEvent.builder(Map.of("text", token)).event("delta").build())
                .concatWithValues(ServerSentEvent.builder(Map.<String, String>of()).event("done").build())
                .onErrorResume(e -> Flux.just(ServerSentEvent.builder(
                        Map.of("message", "Le service IA est momentanément indisponible.")).event("error").build()));
    }
}
