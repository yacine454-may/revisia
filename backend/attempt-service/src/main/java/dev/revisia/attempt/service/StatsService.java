package dev.revisia.attempt.service;

import dev.revisia.attempt.domain.Attempt;
import dev.revisia.attempt.domain.AttemptAnswer;
import dev.revisia.attempt.grpc.QuizAnswerKeyClient;
import dev.revisia.attempt.repository.AttemptRepository;
import dev.revisia.common.error.ApiException;
import dev.revisia.common.security.CurrentUser;
import dev.revisia.grpc.quiz.AnswerKey;
import dev.revisia.grpc.quiz.QuestionKey;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Statistiques du tableau de bord enseignant (exposées en GraphQL). */
// [EXPLICATION] CALCUL DES STATISTIQUES (tableau de bord) et des BULLETINS de l'enseignant.
@Service
public class StatsService {

    /** Tranches de notes sur 20 pour l'histogramme. */
    static final String[] BUCKETS = {"0-4", "4-8", "8-12", "12-16", "16-20"};

    public record QuestionStat(Long questionId, String statement, int answered, int missed, double missRate) {
    }

    public record GradeBucket(String label, int count) {
    }

    // [EXPLICATION] Les chiffres d'un quiz : nombre de tentatives, moyenne, meilleure et plus basse note,
    // histogramme, questions ratées.
    public record QuizStats(Long quizId, String title, int attemptCount, double averageGrade20, double bestGrade20,
                            double worstGrade20, List<GradeBucket> distribution, List<QuestionStat> questions,
                            List<QuestionStat> mostMissed) {
    }

    /** Une note du bulletin. */
    public record Grade(Long quizId, String quizTitle, int score, int total, double grade20, Instant submittedAt) {
    }

    /** Bulletin d'un étudiant : ses notes aux quiz de l'enseignant et sa moyenne. */
    public record StudentBulletin(Long studentId, double average, int quizCount, List<Grade> grades) {
    }

    private final AttemptRepository attempts;
    private final QuizAnswerKeyClient answerKeys;

    public StatsService(AttemptRepository attempts, QuizAnswerKeyClient answerKeys) {
        this.attempts = attempts;
        this.answerKeys = answerKeys;
    }

    /** Bulletins de tous les étudiants ayant passé au moins un des quiz donnés (quiz de l'enseignant uniquement). */
    @Transactional(readOnly = true)
    // [EXPLICATION] Bulletins : vérifie que les quiz appartiennent à l'enseignant (via gRPC), puis regroupe
    // les notes par étudiant.
    public List<StudentBulletin> bulletins(CurrentUser teacher, List<Long> quizIds) {
        teacher.requireTeacher();
        for (Long quizId : quizIds) {
            if (answerKeys.answerKey(quizId).getTeacherId() != teacher.id()) {
                throw ApiException.forbidden("Le quiz " + quizId + " appartient à un autre enseignant.");
            }
        }
        return bulletinsOf(attempts.findByQuizIdInOrderBySubmittedAtAsc(quizIds));
    }

    /** Calcul pur : regroupe les tentatives par étudiant, moyenne sur 20 arrondie au dixième. */
    static List<StudentBulletin> bulletinsOf(List<Attempt> list) {
        Map<Long, List<Attempt>> byStudent = new TreeMap<>();
        for (Attempt a : list) byStudent.computeIfAbsent(a.getStudentId(), id -> new ArrayList<>()).add(a);
        return byStudent.entrySet().stream()
                .map(e -> {
                    List<Grade> grades = e.getValue().stream()
                            .map(a -> new Grade(a.getQuizId(), a.getQuizTitle(), a.getScore(), a.getTotal(), a.grade20(), a.getSubmittedAt()))
                            .toList();
                    double average = round1(grades.stream().mapToDouble(Grade::grade20).average().orElse(0));
                    return new StudentBulletin(e.getKey(), average, grades.size(), grades);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    // [EXPLICATION] Statistiques d'UN quiz (seulement pour son enseignant).
    public QuizStats quizStats(CurrentUser teacher, long quizId) {
        teacher.requireTeacher();
        AnswerKey key = answerKeys.answerKey(quizId);
        if (key.getTeacherId() != teacher.id()) {
            throw ApiException.forbidden("Ce quiz appartient à un autre enseignant.");
        }
        return compute(key, attempts.findByQuizId(quizId));
    }

    /** Calcul pur (testé dans StatsServiceTest). */
    // [EXPLICATION] Le calcul lui-même : moyenne, min, max, répartition en 5 tranches de notes, top 5 des
    // questions ratées.
    static QuizStats compute(AnswerKey key, List<Attempt> list) {
        int n = list.size();
        double avg = n == 0 ? 0 : round1(list.stream().mapToDouble(Attempt::grade20).average().orElse(0));
        double best = list.stream().mapToDouble(Attempt::grade20).max().orElse(0);
        double worst = list.stream().mapToDouble(Attempt::grade20).min().orElse(0);

        int[] counts = new int[BUCKETS.length];
        for (Attempt a : list) counts[Math.min(BUCKETS.length - 1, (int) (a.grade20() / 4))]++;
        List<GradeBucket> distribution = java.util.stream.IntStream.range(0, BUCKETS.length)
                .mapToObj(i -> new GradeBucket(BUCKETS[i], counts[i])).toList();

        List<QuestionStat> questions = key.getQuestionsList().stream()
                .map(q -> questionStat(q, list))
                .toList();
        List<QuestionStat> mostMissed = questions.stream()
                .filter(q -> q.missed() > 0)
                .sorted(Comparator.comparingDouble(QuestionStat::missRate).reversed())
                .limit(5)
                .toList();
        return new QuizStats(key.getQuizId(), key.getTitle(), n, avg, best, worst, distribution, questions, mostMissed);
    }

    private static QuestionStat questionStat(QuestionKey q, List<Attempt> list) {
        int answered = 0;
        int missed = 0;
        for (Attempt a : list) {
            for (AttemptAnswer ans : a.getAnswers()) {
                if (ans.getQuestionId() == q.getQuestionId()) {
                    answered++;
                    if (!ans.isCorrect()) missed++;
                }
            }
        }
        return new QuestionStat(q.getQuestionId(), q.getStatement(), answered, missed,
                answered == 0 ? 0 : round1(missed * 100.0 / answered));
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
