package dev.revisia.quiz.domain;

/**
 * Cycle de vie d'un quiz. Seul PUBLISHED est visible par les étudiants.
 * GENERATING → DRAFT → PUBLISHED ; GENERATING → FAILED → (relance) GENERATING.
 */
public enum QuizStatus {
    GENERATING,
    DRAFT,
    PUBLISHED,
    FAILED
}
