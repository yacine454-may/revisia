package dev.revisia.quiz.dto;

import dev.revisia.quiz.domain.Difficulty;
import dev.revisia.quiz.domain.QuestionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Données reçues du frontend. */
// [EXPLICATION] DTO REÇUS du frontend (les données qu'il envoie).
public final class QuizInputs {

    private QuizInputs() {
    }

    /** Demande de génération (REST). 5 à 20 questions, comme l'impose le sujet. */
    // [EXPLICATION] JSON de POST /api/quizzes : cours, difficulté, nombre de questions (5 à 20, vérifié par
    // @Min/@Max).
    public record GenerateQuizRequest(
            @NotNull Long courseId,
            Difficulty difficulty,
            @NotNull @Min(5) @Max(20) Integer questionCount) {

        public GenerateQuizRequest {
            if (difficulty == null) difficulty = Difficulty.MEDIUM;
        }
    }

    /** Création / modification d'une question pendant la relecture (GraphQL). Type absent = QCM à une réponse. */
    // [EXPLICATION] Une question envoyée par la page de relecture (GraphQL) : énoncé, explication, choix,
    // type.
    public record QuestionInput(String statement, String explanation, List<ChoiceInput> choices, QuestionType type) {

        public QuestionInput {
            if (type == null) type = QuestionType.SINGLE_CHOICE;
        }
    }

    public record ChoiceInput(String text, boolean correct) {
    }
}
