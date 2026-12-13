package dev.revisia.ai.config;

import dev.revisia.ai.dto.GeneratedQuiz;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import static org.assertj.core.api.Assertions.assertThat;

// [EXPLICATION] TEST UNITAIRE du faux modèle : il produit bien un quiz JSON et une explication mot par mot.
class MockChatModelTest {

    private final ChatClient client = ChatClient.builder(new MockChatModel()).build();

    @Test
    void producesStructuredQuizFromCourseText() {
        String prompt = """
                Génère un quiz de 2 questions à choix multiple à partir du cours ci-dessous.
                COURS :
                <<<
                La photosynthèse se déroule dans les chloroplastes des feuilles. La chlorophylle absorbe la lumière bleue et rouge. Court.
                >>>
                """;
        GeneratedQuiz quiz = client.prompt().user(prompt).call().entity(GeneratedQuiz.class);

        assertThat(quiz.questions()).hasSize(2);
        assertThat(quiz.questions().get(0).choices()).hasSize(4);
        assertThat(quiz.questions().get(0).choices().get(quiz.questions().get(0).correctIndex()))
                .contains("chloroplastes");
    }

    @Test
    void streamsExplanationWordByWord() {
        var chunks = client.prompt().user("Explique la photosynthèse").stream().content().collectList().block();
        assertThat(chunks).hasSizeGreaterThan(10);
        assertThat(String.join("", chunks)).startsWith("Mode hors ligne");
    }
}
