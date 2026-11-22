package dev.revisia.attempt.dto;

import dev.revisia.attempt.domain.Attempt;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public final class AttemptDtos {

    private AttemptDtos() {
    }

    /** Envoi d'une tentative. Une question absente de la liste (ou choiceId null) compte comme fausse. */
    public record SubmitAttemptRequest(@NotNull Long quizId, List<AnswerInput> answers) {
        public SubmitAttemptRequest {
            if (answers == null) answers = List.of();
        }
    }

    public record AnswerInput(@NotNull Long questionId, Long choiceId) {
    }

    public record AttemptSummary(Long id, Long quizId, String quizTitle, int score, int total, double grade20,
                                 Instant submittedAt) {
        public static AttemptSummary from(Attempt a) {
            return new AttemptSummary(a.getId(), a.getQuizId(), a.getQuizTitle(), a.getScore(), a.getTotal(),
                    a.grade20(), a.getSubmittedAt());
        }
    }

    public record ChoiceView(Long id, String text) {
    }

    /** Détail d'une question corrigée : choix de l'étudiant, bonne réponse, explication validée par l'enseignant. */
    public record CorrectedQuestion(Long questionId, String statement, List<ChoiceView> choices, Long chosenChoiceId,
                                    Long correctChoiceId, boolean correct, String explanation) {
    }

    public record AttemptResult(AttemptSummary summary, List<CorrectedQuestion> questions) {
    }
}
