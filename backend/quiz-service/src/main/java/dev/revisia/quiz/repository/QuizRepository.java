package dev.revisia.quiz.repository;

import dev.revisia.quiz.domain.Quiz;
import dev.revisia.quiz.domain.QuizStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// [EXPLICATION] Accès à la table quizzes. Spring Data écrit le SQL à partir du nom des méthodes.
public interface QuizRepository extends JpaRepository<Quiz, Long> {

    List<Quiz> findByTeacherIdOrderByCreatedAtDesc(Long teacherId);

    /** Liste étudiant : UNIQUEMENT les quiz publiés (garantie côté backend). */
    // [EXPLICATION] → SELECT * FROM quizzes WHERE status = ? ORDER BY published_at DESC  (catalogue étudiant)
    List<Quiz> findByStatusOrderByPublishedAtDesc(QuizStatus status);

    List<Quiz> findByStatusAndCourseIdOrderByPublishedAtDesc(QuizStatus status, Long courseId);

    /** Anti double-clic : une seule génération en cours par cours et par enseignant. */
    boolean existsByCourseIdAndTeacherIdAndStatus(Long courseId, Long teacherId, QuizStatus status);

    /** Utilisé par course-service avant de supprimer un cours. */
    long countByCourseId(Long courseId);
}
