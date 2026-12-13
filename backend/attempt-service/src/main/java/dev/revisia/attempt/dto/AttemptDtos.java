package dev.revisia.attempt.dto;

import dev.revisia.attempt.domain.Attempt;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

// [EXPLICATION] DTO = les JSON échangés avec le frontend pour les tentatives.
public final class AttemptDtos {

    private AttemptDtos() {
    }

    /** Envoi d'une tentative. Une question absente de la liste (ou sans réponse) compte comme fausse. */
    // [EXPLICATION] JSON reçu quand l'étudiant clique « Valider » : l'id du quiz et ses réponses.
    public record SubmitAttemptRequest(@NotNull Long quizId, List<AnswerInput> answers) {
        public SubmitAttemptRequest {
            if (answers == null) answers = List.of();
        }
    }

    /** Réponse à une question : choiceIds (plusieurs réponses possibles) ou choiceId (une seule). */
    public record AnswerInput(@NotNull Long questionId, Long choiceId, List<Long> choiceIds) {

        public AnswerInput(Long questionId, Long choiceId) {
            this(questionId, choiceId, null);
        }

        /** Les réponses cochées, sans doublon. */
        public List<Long> chosen() {
            if (choiceIds != null) return choiceIds.stream().distinct().toList();
            return choiceId == null ? List.of() : List.of(choiceId);
        }
    }

    // [EXPLICATION] Résumé d'une tentative : quiz, score, note sur 20, date (page Mes résultats).
    public record AttemptSummary(Long id, Long quizId, String quizTitle, int score, int total, double grade20,
                                 Instant submittedAt) {
        public static AttemptSummary from(Attempt a) {
            return new AttemptSummary(a.getId(), a.getQuizId(), a.getQuizTitle(), a.getScore(), a.getTotal(),
                    a.grade20(), a.getSubmittedAt());
        }
    }

    public record ChoiceView(Long id, String text) {
    }

    /** Détail d'une question corrigée : choix de l'étudiant, bonne(s) réponse(s), explication validée par l'enseignant. */
    // [EXPLICATION] Une question CORRIGÉE : ce que l'étudiant a coché, les bonnes réponses, juste ou faux,
    // l'explication.
    public record CorrectedQuestion(Long questionId, String statement, String type, List<ChoiceView> choices,
                                    List<Long> chosenChoiceIds, List<Long> correctChoiceIds, boolean correct,
                                    String explanation) {
    }

    // [EXPLICATION] Le résultat complet renvoyé après l'envoi (page Résultat).
    public record AttemptResult(AttemptSummary summary, List<CorrectedQuestion> questions) {
    }
}
