package dev.revisia.ai.web;

import dev.revisia.ai.dto.GeneratedQuiz;
import dev.revisia.ai.dto.QuizGenerationRequest;
import dev.revisia.ai.dto.SummaryRequest;
import dev.revisia.ai.dto.SummaryResponse;
import dev.revisia.ai.service.QuizGenerationService;
import dev.revisia.ai.service.TutorService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API INTERNE (appelée par quiz-service via Eureka). La gateway ne route pas /internal/** :
 * un navigateur ne peut pas déclencher directement une génération (coût OpenAI, contournement de la relecture).
 */
@RestController
@RequestMapping("/internal/ai")
public class InternalAiController {

    private final QuizGenerationService quizGenerationService;
    private final TutorService tutorService;

    public InternalAiController(QuizGenerationService quizGenerationService, TutorService tutorService) {
        this.quizGenerationService = quizGenerationService;
        this.tutorService = tutorService;
    }

    @PostMapping("/quizzes/generate")
    public GeneratedQuiz generateQuiz(@Valid @RequestBody QuizGenerationRequest request) {
        return quizGenerationService.generate(request);
    }

    @PostMapping("/summary")
    public SummaryResponse summarize(@Valid @RequestBody SummaryRequest request) {
        return new SummaryResponse(tutorService.summarize(request));
    }
}
