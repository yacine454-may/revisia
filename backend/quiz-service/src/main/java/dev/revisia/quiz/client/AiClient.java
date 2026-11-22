package dev.revisia.quiz.client;

import dev.revisia.quiz.domain.Difficulty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

/** REST interne vers ai-service : génération d'un brouillon de quiz à partir du texte du cours. */
@Component
public class AiClient {

    public record GenerateRequest(String text, int questionCount, Difficulty difficulty, String language) {
    }

    public record GeneratedQuestion(String statement, List<String> choices, int correctIndex, String explanation) {
    }

    public record GeneratedQuiz(String title, List<GeneratedQuestion> questions) {
    }

    private final RestClient http;

    public AiClient(RestClient.Builder loadBalancedBuilder) {
        this.http = loadBalancedBuilder.baseUrl("http://ai-service").build();
    }

    /** Appel bloquant (peut durer ~1 min) : toujours appelé depuis un thread @Async. */
    public GeneratedQuiz generate(String courseText, int questionCount, Difficulty difficulty) {
        return http.post().uri("/internal/ai/quizzes/generate")
                .body(new GenerateRequest(courseText, questionCount, difficulty, "fr"))
                .retrieve()
                .body(GeneratedQuiz.class);
    }
}
