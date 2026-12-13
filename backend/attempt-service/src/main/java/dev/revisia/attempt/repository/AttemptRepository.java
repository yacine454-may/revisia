package dev.revisia.attempt.repository;

import dev.revisia.attempt.domain.Attempt;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

// [EXPLICATION] Accès aux tables attempts et attempt_answers. Spring Data écrit le SQL à partir du nom des
// méthodes.
public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    // [EXPLICATION] → l'étudiant a-t-il déjà passé ce quiz ? (une seule tentative autorisée)
    boolean existsByQuizIdAndStudentId(Long quizId, Long studentId);

    Optional<Attempt> findByQuizIdAndStudentId(Long quizId, Long studentId);

    List<Attempt> findByStudentIdOrderBySubmittedAtDesc(Long studentId);

    /** Toutes les tentatives d'un quiz avec leurs réponses (calcul des statistiques). */
    @EntityGraph(attributePaths = "answers")
    List<Attempt> findByQuizId(Long quizId);

    /** Bulletins : toutes les tentatives sur une liste de quiz, de la plus ancienne à la plus récente. */
    List<Attempt> findByQuizIdInOrderBySubmittedAtAsc(Collection<Long> quizIds);
}
