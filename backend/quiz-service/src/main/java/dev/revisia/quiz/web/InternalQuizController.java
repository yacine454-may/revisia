package dev.revisia.quiz.web;

import dev.revisia.quiz.service.QuizService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Appels ENTRE services uniquement (course-service → quiz-service). Protégé par le secret interne
 * (en-tête X-Internal-Token, vérifié par ServiceSecurityFilter) et non routé par la gateway.
 */
// [EXPLICATION] ROUTE INTERNE : course-service demande combien de quiz existent pour un cours (avant de le
// supprimer).
@RestController
public class InternalQuizController {

    private final QuizService quizService;

    public InternalQuizController(QuizService quizService) {
        this.quizService = quizService;
    }

    /** Nombre de quiz (tous statuts) d'un cours : un cours qui a des quiz ne peut pas être supprimé. */
    @GetMapping("/internal/quizzes/count")
    public long countByCourse(@RequestParam long courseId) {
        return quizService.countByCourse(courseId);
    }
}
