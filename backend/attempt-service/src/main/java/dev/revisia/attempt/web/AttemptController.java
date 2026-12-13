package dev.revisia.attempt.web;

import dev.revisia.attempt.dto.AttemptDtos.AttemptResult;
import dev.revisia.attempt.dto.AttemptDtos.AttemptSummary;
import dev.revisia.attempt.dto.AttemptDtos.SubmitAttemptRequest;
import dev.revisia.attempt.service.AttemptService;
import dev.revisia.common.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** REST : envoyer une tentative est une action simple (POST) ; résultats de l'étudiant. */
// [EXPLICATION] CONTRÔLEUR REST des tentatives : /api/attempts/...
@RestController
@RequestMapping("/api/attempts")
public class AttemptController {

    private final AttemptService attemptService;

    public AttemptController(AttemptService attemptService) {
        this.attemptService = attemptService;
    }

    // [EXPLICATION] POST /api/attempts : l'étudiant envoie ses réponses ; réponse 201 avec la note et la
    // correction.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptResult submit(CurrentUser user, @Valid @RequestBody SubmitAttemptRequest request) {
        return attemptService.submit(user, request);
    }

    // [EXPLICATION] GET /api/attempts/mine : toutes mes tentatives (page Mes résultats / Mes notes).
    @GetMapping("/mine")
    public List<AttemptSummary> mine(CurrentUser user) {
        return attemptService.mine(user);
    }

    /** Résultat de l'étudiant pour un quiz (404 s'il ne l'a pas encore passé). */
    // [EXPLICATION] GET /api/attempts/quiz/{quizId} : mon résultat pour un quiz.
    @GetMapping("/quiz/{quizId}")
    public AttemptResult myResultForQuiz(CurrentUser user, @PathVariable long quizId) {
        return attemptService.myResultForQuiz(user, quizId);
    }
}
