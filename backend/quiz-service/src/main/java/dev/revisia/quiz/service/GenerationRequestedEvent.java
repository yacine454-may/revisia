package dev.revisia.quiz.service;

import dev.revisia.quiz.domain.Difficulty;

/** Publié quand un quiz passe en GENERATING ; traité en arrière-plan APRÈS le commit de la transaction. */
// [EXPLICATION] ÉVÉNEMENT interne à quiz-service : « une génération est demandée ». Créé par QuizService, lu
// par QuizGenerationWorker.
public record GenerationRequestedEvent(long quizId, long teacherId, String courseText, int questionCount,
                                       Difficulty difficulty) {
}
