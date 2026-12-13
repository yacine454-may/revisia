package dev.revisia.ai.service;

import dev.revisia.ai.config.AiProperties;
import dev.revisia.ai.dto.Difficulty;
import dev.revisia.ai.dto.GeneratedQuestion;
import dev.revisia.ai.dto.GeneratedQuiz;
import dev.revisia.ai.dto.QuizGenerationRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// [EXPLICATION] TEST UNITAIRE de la génération : l'IA est remplacée par un faux objet (mock) ;
// on vérifie que les questions mal formées sont écartées et que les valeurs par défaut sont appliquées.
class QuizGenerationServiceTest {

    private ChatClient chatClient;
    private QuizGenerationService service;

    @BeforeEach
    void setUp() {
        chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        service = new QuizGenerationService(chatClient, new TextLimiter(new AiProperties(30000)));
    }

    private static GeneratedQuestion valid(String statement) {
        return new GeneratedQuestion(statement, List.of("A", "B", "C", "D"), 2, "Parce que C.");
    }

    @Test
    void requestAppliesDefaults() {
        QuizGenerationRequest request = new QuizGenerationRequest("cours", null, null, null);
        assertThat(request.questionCount()).isEqualTo(5);
        assertThat(request.difficulty()).isEqualTo(Difficulty.MEDIUM);
        assertThat(request.language()).isEqualTo("fr");
    }

    @Test
    void returnsQuizFromModelAndDropsInvalidQuestions() {
        GeneratedQuiz fromModel = new GeneratedQuiz("  Photosynthèse  ", List.of(
                valid("Q1"),
                new GeneratedQuestion("Q2", List.of("A", "B", "C"), 0, "3 choix seulement"),
                new GeneratedQuestion("Q3", List.of("A", "B", "C", "D"), 7, "index hors bornes"),
                new GeneratedQuestion("Q4", List.of("A", "A", "C", "D"), 0, "doublon"),
                valid("Q5")));
        when(chatClient.prompt().user(anyString()).call().entity(GeneratedQuiz.class)).thenReturn(fromModel);

        GeneratedQuiz quiz = service.generate(new QuizGenerationRequest("La photosynthèse...", 5, null, null));

        assertThat(quiz.title()).isEqualTo("Photosynthèse");
        assertThat(quiz.questions()).extracting(GeneratedQuestion::statement).containsExactly("Q1", "Q5");
    }

    @Test
    void limitsToRequestedCount() {
        GeneratedQuiz quiz = service.sanitize(
                new GeneratedQuiz(null, List.of(valid("Q1"), valid("Q2"), valid("Q3"))), 2);
        assertThat(quiz.questions()).hasSize(2);
        assertThat(quiz.title()).isEqualTo("Quiz");
    }

    @Test
    void failsWhenNoValidQuestion() {
        assertThatThrownBy(() -> service.sanitize(new GeneratedQuiz("T", List.of()), 5))
                .isInstanceOf(AiGenerationException.class);
        assertThatThrownBy(() -> service.sanitize(null, 5))
                .isInstanceOf(AiGenerationException.class);
    }

    @Test
    void wrapsUnparseableModelOutput() {
        when(chatClient.prompt().user(anyString()).call().entity(GeneratedQuiz.class))
                .thenThrow(new IllegalStateException("JSON invalide"));

        assertThatThrownBy(() -> service.generate(new QuizGenerationRequest("cours", 3, null, null)))
                .isInstanceOf(AiGenerationException.class);
    }
}
