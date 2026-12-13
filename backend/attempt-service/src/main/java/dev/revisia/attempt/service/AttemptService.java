package dev.revisia.attempt.service;

import dev.revisia.attempt.domain.Attempt;
import dev.revisia.attempt.domain.AttemptAnswer;
import dev.revisia.attempt.dto.AttemptDtos.AttemptResult;
import dev.revisia.attempt.dto.AttemptDtos.AttemptSummary;
import dev.revisia.attempt.dto.AttemptDtos.ChoiceView;
import dev.revisia.attempt.dto.AttemptDtos.CorrectedQuestion;
import dev.revisia.attempt.dto.AttemptDtos.SubmitAttemptRequest;
import dev.revisia.attempt.grpc.QuizAnswerKeyClient;
import dev.revisia.attempt.repository.AttemptRepository;
import dev.revisia.common.error.ApiException;
import dev.revisia.common.security.CurrentUser;
import dev.revisia.grpc.quiz.AnswerKey;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// [EXPLICATION] LOGIQUE MÉTIER des tentatives.
@Service
public class AttemptService {

    private final AttemptRepository attempts;
    private final QuizAnswerKeyClient answerKeys;

    public AttemptService(AttemptRepository attempts, QuizAnswerKeyClient answerKeys) {
        this.attempts = attempts;
        this.answerKeys = answerKeys;
    }

    /** Correction immédiate : note + détail des réponses. */
    @Transactional
    // [EXPLICATION] ENVOI D'UNE TENTATIVE (bouton Valider) :
    // 1) vérifie que c'est un étudiant et qu'il n'a pas déjà passé ce quiz ;
    // 2) demande le corrigé à quiz-service par gRPC ;
    // 3) corrige avec Grader ; 4) enregistre ; 5) renvoie la note et le détail.
    public AttemptResult submit(CurrentUser student, SubmitAttemptRequest request) {
        student.requireStudent();
        if (attempts.existsByQuizIdAndStudentId(request.quizId(), student.id())) {
            throw ApiException.conflict("Vous avez déjà passé ce quiz (une seule tentative autorisée).");
        }
        // [EXPLICATION] Appel gRPC → quiz-service : les bonnes réponses ne passent JAMAIS par le navigateur.
        AnswerKey key = answerKeys.answerKey(request.quizId()); // gRPC → quiz-service
        if (!key.getPublished()) throw ApiException.notFound("Quiz introuvable."); // brouillon : invisible

        Attempt attempt = new Attempt(request.quizId(), student.id(), key.getTitle());
        Grader.grade(key, request.answers()).forEach(attempt::addAnswer);
        try {
            attempts.saveAndFlush(attempt);
        // [EXPLICATION] Deux envois en même temps : la contrainte UNIQUE de la base refuse le 2e.
        } catch (DataIntegrityViolationException e) { // double envoi simultané : la contrainte UNIQUE tranche
            throw ApiException.conflict("Vous avez déjà passé ce quiz (une seule tentative autorisée).");
        }
        return toResult(attempt, key);
    }

    @Transactional(readOnly = true)
    public List<AttemptSummary> mine(CurrentUser student) {
        return attempts.findByStudentIdOrderBySubmittedAtDesc(student.id()).stream().map(AttemptSummary::from).toList();
    }

    @Transactional(readOnly = true)
    // [EXPLICATION] Revoir son résultat d'un quiz déjà passé (page Résultat).
    public AttemptResult myResultForQuiz(CurrentUser student, long quizId) {
        Attempt attempt = attempts.findByQuizIdAndStudentId(quizId, student.id())
                .orElseThrow(() -> ApiException.notFound("Aucune tentative pour ce quiz."));
        return toResult(attempt, answerKeys.answerKey(quizId));
    }

    private AttemptResult toResult(Attempt attempt, AnswerKey key) {
        Map<Long, AttemptAnswer> byQuestion = attempt.getAnswers().stream()
                .collect(Collectors.toMap(AttemptAnswer::getQuestionId, Function.identity()));
        List<CorrectedQuestion> questions = key.getQuestionsList().stream()
                .map(q -> {
                    AttemptAnswer a = byQuestion.get(q.getQuestionId());
                    return new CorrectedQuestion(q.getQuestionId(), q.getStatement(),
                            q.getType().isEmpty() ? "SINGLE_CHOICE" : q.getType(),
                            q.getChoicesList().stream().map(c -> new ChoiceView(c.getChoiceId(), c.getText())).toList(),
                            a == null ? List.of() : a.getChosenIds(), List.copyOf(Grader.correctIds(q)),
                            a != null && a.isCorrect(), q.getExplanation());
                })
                .toList();
        return new AttemptResult(AttemptSummary.from(attempt), questions);
    }
}
