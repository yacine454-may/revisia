package dev.revisia.quiz.seed;

import dev.revisia.quiz.domain.Choice;

import java.util.List;

/** Accès de test aux données du seed (types package-private). */
// [EXPLICATION] Outil pour les TESTS : donne accès aux questions de démo (QuizSeeder) depuis le dossier test.
public final class QuizSeederAccess {

    private QuizSeederAccess() {
    }

    public static List<Object> allQuestions() {
        return QuizSeeder.QUIZZES.stream().flatMap(q -> q.questions().stream()).map(q -> (Object) q).toList();
    }

    public static List<Choice> choices(Object q) {
        return QuizSeeder.choices((QuizSeeder.Q) q);
    }

    public static int correctIndex(Object q) {
        return ((QuizSeeder.Q) q).correct();
    }

    public static String firstAnswer(Object q) {
        return ((QuizSeeder.Q) q).answers()[0];
    }

    public static String statement(Object q) {
        return ((QuizSeeder.Q) q).statement();
    }
}
