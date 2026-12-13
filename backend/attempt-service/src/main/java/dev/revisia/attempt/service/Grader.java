package dev.revisia.attempt.service;

import dev.revisia.attempt.domain.AttemptAnswer;
import dev.revisia.attempt.dto.AttemptDtos.AnswerInput;
import dev.revisia.common.error.ApiException;
import dev.revisia.grpc.quiz.AnswerKey;
import dev.revisia.grpc.quiz.QuestionKey;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Correction d'une tentative à partir du corrigé gRPC. Fonction pure : testée dans GraderAndStatsTest.
 * Une question est juste si l'étudiant a coché EXACTEMENT les bonnes réponses
 * (une seule pour un QCM ou un Vrai/Faux, toutes les bonnes et aucune fausse pour « plusieurs réponses »).
 */
// [EXPLICATION] LA CORRECTION. Une question est juste si l'étudiant a coché EXACTEMENT les bonnes réponses.
// Une question sans réponse compte fausse. Testée dans GraderAndStatsTest.
public final class Grader {

    private Grader() {
    }

    public static List<AttemptAnswer> grade(AnswerKey key, List<AnswerInput> answers) {
        Map<Long, List<Long>> chosen = new HashMap<>();
        for (AnswerInput a : answers) {
            if (chosen.put(a.questionId(), a.chosen()) != null) {
                throw ApiException.badRequest("Plusieurs réponses envoyées pour la question " + a.questionId() + ".");
            }
        }
        // [EXPLICATION] Sécurité : refuse une question ou une réponse qui n'appartient pas à ce quiz (requête
        // trafiquée).
        for (Long questionId : chosen.keySet()) {
            if (key.getQuestionsList().stream().noneMatch(q -> q.getQuestionId() == questionId)) {
                throw ApiException.badRequest("La question " + questionId + " n'appartient pas à ce quiz.");
            }
        }
        // On parcourt TOUTES les questions du quiz : une question sans réponse compte fausse.
        return key.getQuestionsList().stream()
                .map(q -> {
                    List<Long> ids = chosen.getOrDefault(q.getQuestionId(), List.of());
                    if (!ids.stream().allMatch(id -> belongsTo(q, id))) {
                        throw ApiException.badRequest("Réponse invalide pour la question " + q.getQuestionId() + ".");
                    }
                    if (!"MULTIPLE_CHOICE".equals(q.getType()) && ids.size() > 1) {
                        throw ApiException.badRequest("Une seule réponse est attendue pour la question " + q.getQuestionId() + ".");
                    }
                    // [EXPLICATION] Compare l'ensemble coché avec l'ensemble des bonnes réponses.
                    boolean correct = !ids.isEmpty() && new HashSet<>(ids).equals(correctIds(q));
                    return new AttemptAnswer(q.getQuestionId(), ids, correct);
                })
                .toList();
    }

    /** Bonnes réponses d'une question (liste complète, ou la seule bonne réponse pour un corrigé ancien). */
    public static Set<Long> correctIds(QuestionKey q) {
        return q.getCorrectChoiceIdsCount() > 0 ? new HashSet<>(q.getCorrectChoiceIdsList()) : Set.of(q.getCorrectChoiceId());
    }

    private static boolean belongsTo(QuestionKey q, long choiceId) {
        return q.getChoicesList().stream().anyMatch(c -> c.getChoiceId() == choiceId);
    }
}
