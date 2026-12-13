package dev.revisia.course.repository;

import dev.revisia.course.domain.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// [EXPLICATION] Accès à la table courses. Spring Data écrit le SQL à partir du nom des méthodes.
public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findAllByOrderByCreatedAtDesc();

    // [EXPLICATION] → SELECT * FROM courses WHERE teacher_id = ? ORDER BY created_at DESC  (« Mes cours »)
    List<Course> findByTeacherIdOrderByCreatedAtDesc(Long teacherId);
}
