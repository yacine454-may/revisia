package dev.revisia.quiz.repository;

import dev.revisia.quiz.domain.Question;
import org.springframework.data.jpa.repository.JpaRepository;

// [EXPLICATION] Accès à la table questions (méthodes de base : findById, save, delete...).
public interface QuestionRepository extends JpaRepository<Question, Long> {
}
