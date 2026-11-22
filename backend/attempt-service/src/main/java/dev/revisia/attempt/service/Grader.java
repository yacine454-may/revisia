package dev.revisia.attempt.service;

import dev.revisia.attempt.domain.AttemptAnswer;
import dev.revisia.attempt.dto.AttemptDtos.AnswerInput;
import dev.revisia.common.error.ApiException;
import dev.revisia.grpc.quiz.AnswerKey;
import dev.revisia.grpc.quiz.QuestionKey;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Correction d'une tentative à partir du corrigé gRPC. Fonction pure : testée dans GraderTest. */
public final class Grader {

    private Grader() {
    }

    public static List<AttemptAnswer> grade(AnswerKey key, List<AnswerInput> answers) {
        Map<Long, Long> chosen = new HashMap<>();
        for (AnswerInput a : answers) {
            if (chosen.put(a.questionId(), a.choiceId()) != null) {
                throw ApiException.badRequest("Plusieurs réponses envoyées pour la question " + a.questionId() + ".");
            }
        }
        for (Long questionId : chosen.keySet()) {
            if (key.getQuestionsList().stream().noneMatch(q -> q.getQuestionId() == questionId)) {
                throw ApiException.badRequest("La question " + questionId + " n'appartient pas à ce quiz.");
            }
        }
        // On parcourt TOUTES les questions du quiz : une question sans réponse compte fausse.
        return key.getQuestionsList().stream()
                .map(q -> {
                    Long choiceId = chosen.get(q.getQuestionId());
                    if (choiceId != null && !belongsTo(q, choiceId)) {
                        throw ApiException.badRequest("Réponse invalide pour la question " + q.getQuestionId() + ".");
                    }
                    return new AttemptAnswer(q.getQuestionId(), choiceId,
                            choiceId != null && choiceId == q.getCorrectChoiceId());
                })
                .toList();
    }

    private static boolean belongsTo(QuestionKey q, long choiceId) {
        return q.getChoicesList().stream().anyMatch(c -> c.getChoiceId() == choiceId);
    }
}
