package dev.revisia.course.web;

import dev.revisia.course.domain.Course;
import dev.revisia.course.service.CourseService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Appels ENTRE services uniquement (quiz-service → course-service, via Eureka).
 * La gateway ne route pas /internal/** : ces URL ne sont pas accessibles depuis le navigateur.
 */
// [EXPLICATION] ROUTE INTERNE (service → service) : quiz-service appelle GET /internal/courses/{id}/text
// pour récupérer le texte du cours avant de l'envoyer à l'IA. La gateway ne route pas /internal : le
// navigateur ne peut pas l'appeler.
@RestController
public class InternalCourseController {

    public record CourseText(Long id, Long teacherId, String title, String text) {
    }

    private final CourseService courseService;

    public InternalCourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/internal/courses/{id}/text")
    public CourseText text(@PathVariable long id) {
        Course c = courseService.find(id);
        return new CourseText(c.getId(), c.getTeacherId(), c.getTitle(), c.getPdfText());
    }
}
