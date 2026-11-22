package dev.revisia.quiz.service;

import dev.revisia.quiz.client.AiClient;
import dev.revisia.quiz.client.AiClient.GeneratedQuiz;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClientResponseException;

/**
 * Génération en ARRIÈRE-PLAN. L'enseignant a déjà reçu sa réponse (202 Accepted) :
 * 1. @TransactionalEventListener(AFTER_COMMIT) : on démarre seulement quand le quiz GENERATING est bien en base ;
 * 2. @Async : sur un autre thread, la requête HTTP de l'enseignant n'attend pas ;
 * 3. à la fin, le quiz passe en DRAFT (ou FAILED) et l'enseignant est notifié par SSE.
 */
@Component
public class QuizGenerationWorker {

    private static final Logger log = LoggerFactory.getLogger(QuizGenerationWorker.class);

    private final AiClient aiClient;
    private final QuizService quizService;
    private final NotificationHub notifications;

    public QuizGenerationWorker(AiClient aiClient, QuizService quizService, NotificationHub notifications) {
        this.aiClient = aiClient;
        this.quizService = quizService;
        this.notifications = notifications;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onGenerationRequested(GenerationRequestedEvent event) {
        log.info("Génération IA du quiz {} ({} questions)...", event.quizId(), event.questionCount());
        try {
            GeneratedQuiz generated = aiClient.generate(event.courseText(), event.questionCount(), event.difficulty());
            notifications.quizStatusChanged(event.teacherId(), quizService.completeGeneration(event.quizId(), generated));
            log.info("Quiz {} : brouillon prêt", event.quizId());
        } catch (Exception e) {
            String reason = e instanceof RestClientResponseException r && r.getStatusCode().value() == 502
                    ? "Le service d'IA (OpenAI) n'a pas pu générer le quiz. Réessayez."
                    : "La génération a échoué (service d'IA indisponible). Réessayez.";
            log.warn("Quiz {} : échec de génération : {}", event.quizId(), e.getMessage());
            notifications.quizStatusChanged(event.teacherId(), quizService.failGeneration(event.quizId(), reason));
        }
    }
}
