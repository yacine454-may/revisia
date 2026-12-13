package dev.revisia.quiz.web;

import dev.revisia.common.security.CurrentUser;
import dev.revisia.common.storage.FileStorage;
import dev.revisia.quiz.dto.QuizInputs.GenerateQuizRequest;
import dev.revisia.quiz.dto.QuizViews.QuizSummary;
import dev.revisia.quiz.dto.QuizViews.StudentQuiz;
import dev.revisia.quiz.dto.QuizViews.TeacherQuestion;
import dev.revisia.quiz.service.NotificationHub;
import dev.revisia.quiz.service.QuizService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Duration;
import java.util.List;

/**
 * REST : les ACTIONS simples (lancer une génération, publier, supprimer, déposer une image)
 * et les lectures côté étudiant. La relecture détaillée passe par GraphQL (QuizGraphQlController).
 */
// [EXPLICATION] CONTRÔLEUR REST des quiz : les actions simples (générer, publier, supprimer) et les pages
// étudiant.
@RestController
public class QuizRestController {

    private final QuizService quizService;
    private final NotificationHub notifications;
    private final FileStorage storage;

    public QuizRestController(QuizService quizService, NotificationHub notifications, FileStorage storage) {
        this.quizService = quizService;
        this.notifications = notifications;
        this.storage = storage;
    }

    // ----- Enseignant -----

    /** 202 Accepted : la demande est prise en compte, le résultat arrivera plus tard (SSE). */
    // [EXPLICATION] POST /api/quizzes : lancer une génération. Réponse 202 Accepted = « c'est en cours ».
    @PostMapping("/api/quizzes")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public QuizSummary generate(CurrentUser user, @Valid @RequestBody GenerateQuizRequest request) {
        return quizService.requestGeneration(user, request);
    }

    @GetMapping("/api/quizzes/mine")
    public List<QuizSummary> mine(CurrentUser user) {
        return quizService.mine(user);
    }

    // [EXPLICATION] POST /api/quizzes/{id}/publish : publier le quiz.
    @PostMapping("/api/quizzes/{id}/publish")
    public QuizSummary publish(CurrentUser user, @PathVariable long id) {
        return quizService.publish(user, id);
    }

    @PostMapping("/api/quizzes/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public QuizSummary retry(CurrentUser user, @PathVariable long id) {
        return quizService.retryGeneration(user, id);
    }

    @DeleteMapping("/api/quizzes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(CurrentUser user, @PathVariable long id) {
        quizService.delete(user, id);
    }

    @PostMapping(value = "/api/quizzes/questions/{questionId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TeacherQuestion uploadQuestionImage(CurrentUser user, @PathVariable long questionId,
                                               @RequestPart("file") MultipartFile file) {
        return quizService.setQuestionImage(user, questionId, file);
    }

    /** Flux SSE : l'enseignant est prévenu quand un brouillon est prêt (ou en échec). */
    // [EXPLICATION] GET /api/quizzes/events : le flux SSE (text/event-stream) des notifications de
    // l'enseignant.
    @GetMapping(value = "/api/quizzes/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(CurrentUser user) {
        return notifications.subscribe(user.requireTeacher().id());
    }

    // ----- Étudiant -----

    // [EXPLICATION] GET /api/quizzes/published : les quiz publiés (catalogue de l'étudiant).
    @GetMapping("/api/quizzes/published")
    public List<QuizSummary> published(CurrentUser user, @RequestParam(required = false) Long courseId) {
        return quizService.published(courseId);
    }

    // [EXPLICATION] GET /api/quizzes/{id}/play : le quiz à passer, sans les bonnes réponses.
    @GetMapping("/api/quizzes/{id}/play")
    public StudentQuiz play(CurrentUser user, @PathVariable long id) {
        return quizService.studentQuiz(id);
    }

    // ----- Multimédia -----

    @GetMapping("/api/media/questions/{file}")
    public ResponseEntity<Resource> questionImage(@PathVariable String file) {
        return ResponseEntity.ok()
                .contentType(storage.mediaType(file))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)))
                .body(storage.load(QuizService.QUESTION_IMAGE_FOLDER, file));
    }
}
