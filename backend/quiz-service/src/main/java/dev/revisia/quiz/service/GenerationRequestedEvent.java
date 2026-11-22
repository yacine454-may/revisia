package dev.revisia.quiz.service;

import dev.revisia.quiz.domain.Difficulty;

/** Publié quand un quiz passe en GENERATING ; traité en arrière-plan APRÈS le commit de la transaction. */
public record GenerationRequestedEvent(long quizId, long teacherId, String courseText, int questionCount,
                                       Difficulty difficulty) {
}
