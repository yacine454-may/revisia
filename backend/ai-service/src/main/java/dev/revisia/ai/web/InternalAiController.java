package dev.revisia.ai.web;

import dev.revisia.ai.dto.GeneratedQuiz;
import dev.revisia.ai.dto.QuizGenerationRequest;
import dev.revisia.ai.service.QuizGenerationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API INTERNE (appelée par quiz-service via Eureka). La gateway ne route pas /internal/** :
 * un navigateur ne peut pas déclencher directement une génération (coût OpenAI, contournement de la relecture).
 */
// [EXPLICATION] ROUTE INTERNE : POST /internal/ai/quizzes/generate, appelée seulement par quiz-service (avec
// le secret).
// Le navigateur ne peut pas l'appeler : chaque génération coûte un appel à l'IA.
@RestController
@RequestMapping("/internal/ai")
public class InternalAiController {

    private final QuizGenerationService quizGenerationService;

    public InternalAiController(QuizGenerationService quizGenerationService) {
        this.quizGenerationService = quizGenerationService;
    }

    @PostMapping("/quizzes/generate")
    public GeneratedQuiz generateQuiz(@Valid @RequestBody QuizGenerationRequest request) {
        return quizGenerationService.generate(request);
    }
}
