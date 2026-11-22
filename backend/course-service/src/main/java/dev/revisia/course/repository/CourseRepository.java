package dev.revisia.course.repository;

import dev.revisia.course.domain.Course;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourseRepository extends JpaRepository<Course, Long> {

    List<Course> findAllByOrderByCreatedAtDesc();

    List<Course> findByTeacherIdOrderByCreatedAtDesc(Long teacherId);
}
