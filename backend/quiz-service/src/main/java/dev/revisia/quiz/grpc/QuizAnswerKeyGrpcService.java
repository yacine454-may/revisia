package dev.revisia.quiz.grpc;

import dev.revisia.common.error.ApiException;
import dev.revisia.grpc.quiz.AnswerKey;
import dev.revisia.grpc.quiz.AnswerKeyRequest;
import dev.revisia.grpc.quiz.ChoiceInfo;
import dev.revisia.grpc.quiz.ListPublishedRequest;
import dev.revisia.grpc.quiz.PublishedQuizList;
import dev.revisia.grpc.quiz.QuestionKey;
import dev.revisia.grpc.quiz.QuizAnswerKeyServiceGrpc;
import dev.revisia.quiz.domain.Choice;
import dev.revisia.quiz.domain.Question;
import dev.revisia.quiz.domain.Quiz;
import dev.revisia.quiz.domain.QuizStatus;
import dev.revisia.quiz.service.QuizService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.springframework.stereotype.Service;

/**
 * Serveur gRPC (port 9093, contrat : grpc-api/src/main/proto/quiz_answer_key.proto).
 * Appelé par attempt-service pour corriger une tentative. Port non exposé par la gateway.
 */
// [EXPLICATION] SERVEUR gRPC (port 9093). attempt-service l'appelle pour avoir les BONNES RÉPONSES d'un quiz
// et corriger.
// Le contrat (messages et méthodes) est dans grpc-api/src/main/proto/quiz_answer_key.proto ;
// la classe mère QuizAnswerKeyServiceImplBase est GÉNÉRÉE à partir de ce fichier.
@Service
public class QuizAnswerKeyGrpcService extends QuizAnswerKeyServiceGrpc.QuizAnswerKeyServiceImplBase {

    private final QuizService quizService;

    public QuizAnswerKeyGrpcService(QuizService quizService) {
        this.quizService = quizService;
    }

    @Override
    // [EXPLICATION] Méthode gRPC GetAnswerKey : reçoit un id de quiz, renvoie toutes ses questions avec les
    // bonnes réponses.
    public void getAnswerKey(AnswerKeyRequest request, StreamObserver<AnswerKey> response) {
        Quiz quiz;
        try {
            quiz = quizService.quizWithAnswers(request.getQuizId());
        } catch (ApiException e) {
            response.onError(Status.NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
            return;
        }
        AnswerKey.Builder key = AnswerKey.newBuilder()
                .setQuizId(quiz.getId())
                .setTitle(quiz.getTitle())
                .setTeacherId(quiz.getTeacherId())
                .setPublished(quiz.getStatus() == QuizStatus.PUBLISHED);
        for (Question q : quiz.getQuestions()) {
            QuestionKey.Builder qk = QuestionKey.newBuilder()
                    .setQuestionId(q.getId())
                    .setStatement(q.getStatement())
                    .setExplanation(q.getExplanation() == null ? "" : q.getExplanation())
                    .setType(q.getType().name());
            for (Choice c : q.getChoices()) {
                qk.addChoices(ChoiceInfo.newBuilder().setChoiceId(c.getId()).setText(c.getText()));
                if (c.isCorrect()) {
                    if (qk.getCorrectChoiceIdsCount() == 0) qk.setCorrectChoiceId(c.getId());
                    qk.addCorrectChoiceIds(c.getId());
                }
            }
            key.addQuestions(qk);
        }
        // [EXPLICATION] onNext envoie la réponse, onCompleted termine l'appel.
        response.onNext(key.build());
        response.onCompleted();
    }

    @Override
    // [EXPLICATION] Méthode gRPC ListPublishedQuizzes : les ids des quiz publiés (pour les statistiques).
    public void listPublishedQuizzes(ListPublishedRequest request, StreamObserver<PublishedQuizList> response) {
        response.onNext(PublishedQuizList.newBuilder().addAllQuizIds(quizService.publishedIds()).build());
        response.onCompleted();
    }
}
