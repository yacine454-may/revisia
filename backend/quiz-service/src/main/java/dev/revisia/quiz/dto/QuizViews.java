package dev.revisia.quiz.dto;

import dev.revisia.quiz.domain.Choice;
import dev.revisia.quiz.domain.Difficulty;
import dev.revisia.quiz.domain.Question;
import dev.revisia.quiz.domain.QuestionType;
import dev.revisia.quiz.domain.Quiz;
import dev.revisia.quiz.domain.QuizStatus;

import java.time.Instant;
import java.util.List;

/**
 * Vues renvoyées par l'API. Deux familles bien séparées :
 * - vues ENSEIGNANT (avec les bonnes réponses) : relecture ;
 * - vues ÉTUDIANT (sans le champ correct ni l'explication) : passage du quiz.
 * Les entités JPA ne sortent jamais du service (pas de fuite de données ni de chargement paresseux hors transaction).
 */
// [EXPLICATION] DTO RENVOYÉS au frontend. Deux familles :
// - vues ENSEIGNANT : avec les bonnes réponses (pour la relecture) ;
// - vues ÉTUDIANT : SANS les bonnes réponses (sinon l'étudiant pourrait tricher en regardant le JSON).
public final class QuizViews {

    private QuizViews() {
    }

    static String imageUrlOf(Question q) {
        return q.getImageFile() == null ? null : "/api/media/questions/" + q.getImageFile();
    }

    /** Ligne de liste (enseignant ou étudiant). */
    // [EXPLICATION] Une ligne de liste de quiz (pages Mes quiz et Catalogue).
    public record QuizSummary(Long id, Long courseId, Long teacherId, String title, Difficulty difficulty,
                              QuizStatus status, int questionCount, int requestedCount, String failureReason,
                              Instant createdAt, Instant publishedAt) {
        public static QuizSummary from(Quiz q) {
            return new QuizSummary(q.getId(), q.getCourseId(), q.getTeacherId(), q.getTitle(), q.getDifficulty(),
                    q.getStatus(), q.getQuestions().size(), q.getRequestedCount(), q.getFailureReason(),
                    q.getCreatedAt(), q.getPublishedAt());
        }
    }

    // ---------- Enseignant ----------

    // [EXPLICATION] Choix vu par l'ENSEIGNANT : il contient « correct ».
    public record TeacherChoice(Long id, String text, boolean correct) {
        static TeacherChoice from(Choice c) {
            return new TeacherChoice(c.getId(), c.getText(), c.isCorrect());
        }
    }

    public record TeacherQuestion(Long id, QuestionType type, String statement, String explanation, String imageUrl,
                                  int position, boolean aiGenerated, List<TeacherChoice> choices) {
        public static TeacherQuestion from(Question q) {
            return new TeacherQuestion(q.getId(), q.getType(), q.getStatement(), q.getExplanation(), imageUrlOf(q),
                    q.getPosition(), q.isAiGenerated(), q.getChoices().stream().map(TeacherChoice::from).toList());
        }
    }

    public record TeacherQuiz(Long id, Long courseId, String title, Difficulty difficulty, QuizStatus status,
                              String failureReason, int requestedCount, Instant createdAt, Instant publishedAt,
                              List<TeacherQuestion> questions) {
        public static TeacherQuiz from(Quiz q) {
            return new TeacherQuiz(q.getId(), q.getCourseId(), q.getTitle(), q.getDifficulty(), q.getStatus(),
                    q.getFailureReason(), q.getRequestedCount(), q.getCreatedAt(), q.getPublishedAt(),
                    q.getQuestions().stream().map(TeacherQuestion::from).toList());
        }
    }

    // ---------- Étudiant ----------

    // [EXPLICATION] Choix vu par l'ÉTUDIANT : seulement l'id et le texte, PAS « correct ».
    public record StudentChoice(Long id, String text) {
    }

    public record StudentQuestion(Long id, QuestionType type, String statement, String imageUrl,
                                  List<StudentChoice> choices) {
    }

    public record StudentQuiz(Long id, Long courseId, String title, Difficulty difficulty,
                              List<StudentQuestion> questions) {
        public static StudentQuiz from(Quiz q) {
            return new StudentQuiz(q.getId(), q.getCourseId(), q.getTitle(), q.getDifficulty(),
                    q.getQuestions().stream().map(question -> new StudentQuestion(question.getId(), question.getType(),
                            question.getStatement(), imageUrlOf(question),
                            question.getChoices().stream().map(c -> new StudentChoice(c.getId(), c.getText())).toList()))
                            .toList());
        }
    }
}
