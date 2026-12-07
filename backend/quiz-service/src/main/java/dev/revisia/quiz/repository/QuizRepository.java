package dev.revisia.quiz.repository;

import dev.revisia.quiz.domain.Quiz;
import dev.revisia.quiz.domain.QuizStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    List<Quiz> findByTeacherIdOrderByCreatedAtDesc(Long teacherId);

    /** Liste étudiant : UNIQUEMENT les quiz publiés (garantie côté backend). */
    List<Quiz> findByStatusOrderByPublishedAtDesc(QuizStatus status);

    List<Quiz> findByStatusAndCourseIdOrderByPublishedAtDesc(QuizStatus status, Long courseId);

    /** Anti double-clic : une seule génération en cours par cours et par enseignant. */
    boolean existsByCourseIdAndTeacherIdAndStatus(Long courseId, Long teacherId, QuizStatus status);

    /** Utilisé par course-service avant de supprimer un cours. */
    long countByCourseId(Long courseId);
}
