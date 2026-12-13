package dev.revisia.attempt.seed;

import dev.revisia.attempt.domain.Attempt;
import dev.revisia.attempt.domain.AttemptAnswer;
import dev.revisia.attempt.grpc.QuizAnswerKeyClient;
import dev.revisia.attempt.repository.AttemptRepository;
import dev.revisia.grpc.quiz.AnswerKey;
import dev.revisia.grpc.quiz.ChoiceInfo;
import dev.revisia.grpc.quiz.QuestionKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Random;

/**
 * Données de test : tentatives des étudiants 4..43 (user-service) sur les quiz publiés (quiz-service),
 * pour que le tableau de bord soit parlant dès le premier lancement.
 * Chaque étudiant a un « niveau » aléatoire ; certaines questions sont plus difficiles que d'autres.
 * Lancé en arrière-plan : on attend que quiz-service réponde en gRPC (jusqu'à ~3 min).
 */
// [EXPLICATION] Tentatives de DÉMO : les 40 étudiants de démo passent les quiz publiés, pour que le tableau
// de bord
// ait des chiffres dès le premier lancement. Il attend que quiz-service soit prêt (gRPC).
@Component
@EnableAsync
public class AttemptSeeder {

    private static final Logger log = LoggerFactory.getLogger(AttemptSeeder.class);
    static final long FIRST_STUDENT_ID = 4;
    static final long LAST_STUDENT_ID = 43;

    private final AttemptRepository attempts;
    private final QuizAnswerKeyClient answerKeys;
    private final TransactionTemplate tx;

    public AttemptSeeder(AttemptRepository attempts, QuizAnswerKeyClient answerKeys, TransactionTemplate tx) {
        this.attempts = attempts;
        this.answerKeys = answerKeys;
        this.tx = tx;
    }

    @Async
    @EventListener(ApplicationReadyEvent.class)
    public void seed() {
        if (attempts.count() > 0) return;
        List<Long> quizIds = waitForPublishedQuizzes();
        if (quizIds.isEmpty()) return;

        Random random = new Random(7); // graine fixe : mêmes données à chaque réinitialisation
        int created = 0;
        for (Long quizId : quizIds) {
            AnswerKey key = answerKeys.answerKey(quizId);
            double[] questionDifficulty = key.getQuestionsList().stream().mapToDouble(q -> random.nextDouble() * 0.3).toArray();
            for (long student = FIRST_STUDENT_ID; student <= LAST_STUDENT_ID; student++) {
                Random studentRandom = new Random(student * 31);
                double level = 0.45 + studentRandom.nextDouble() * 0.55; // 45 % à 100 % de chances de base
                if (random.nextDouble() > 0.8) continue;                // ~80 % des étudiants ont passé le quiz
                Attempt attempt = new Attempt(quizId, student, key.getTitle());
                for (int i = 0; i < key.getQuestionsCount(); i++) {
                    QuestionKey q = key.getQuestions(i);
                    boolean correct = random.nextDouble() < level - questionDifficulty[i];
                    attempt.addAnswer(new AttemptAnswer(q.getQuestionId(),
                            correct ? q.getCorrectChoiceId() : wrongChoice(q, random), correct));
                }
                attempt.setSubmittedAt(Instant.now().minus(random.nextInt(15 * 24), ChronoUnit.HOURS));
                tx.executeWithoutResult(s -> attempts.save(attempt));
                created++;
            }
        }
        log.info("Données de test : {} tentatives créées sur {} quiz publiés", created, quizIds.size());
    }

    private static Long wrongChoice(QuestionKey q, Random random) {
        List<ChoiceInfo> wrong = q.getChoicesList().stream()
                .filter(c -> c.getChoiceId() != q.getCorrectChoiceId()).toList();
        return wrong.get(random.nextInt(wrong.size())).getChoiceId();
    }

    private List<Long> waitForPublishedQuizzes() {
        for (int i = 0; i < 36; i++) {
            try {
                return answerKeys.publishedQuizIds();
            } catch (RuntimeException e) {
                if (i == 0) log.info("Données de test : en attente de quiz-service (gRPC)...");
                try {
                    Thread.sleep(5_000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return List.of();
                }
            }
        }
        log.warn("Données de test : quiz-service injoignable, aucune tentative créée.");
        return List.of();
    }
}
