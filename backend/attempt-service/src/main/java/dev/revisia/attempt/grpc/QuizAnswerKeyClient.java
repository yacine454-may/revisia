package dev.revisia.attempt.grpc;

import dev.revisia.common.error.ApiException;
import dev.revisia.grpc.quiz.AnswerKey;
import dev.revisia.grpc.quiz.AnswerKeyRequest;
import dev.revisia.grpc.quiz.ListPublishedRequest;
import dev.revisia.grpc.quiz.QuizAnswerKeyServiceGrpc;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Client gRPC du corrigé (quiz-service). Le canal "quiz" est configuré dans config-repo/attempt-service.yml
 * (spring.grpc.client.channels.quiz.address).
 */
@Component
public class QuizAnswerKeyClient {

    private final QuizAnswerKeyServiceGrpc.QuizAnswerKeyServiceBlockingStub stub;

    public QuizAnswerKeyClient(GrpcChannelFactory channels) {
        this.stub = QuizAnswerKeyServiceGrpc.newBlockingStub(channels.createChannel("quiz"));
    }

    public AnswerKey answerKey(long quizId) {
        try {
            return stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                    .getAnswerKey(AnswerKeyRequest.newBuilder().setQuizId(quizId).build());
        } catch (StatusRuntimeException e) {
            if (e.getStatus().getCode() == Status.Code.NOT_FOUND) throw ApiException.notFound("Quiz introuvable.");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Le service des quiz est indisponible. Réessayez.");
        }
    }

    public List<Long> publishedQuizIds() {
        return stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listPublishedQuizzes(ListPublishedRequest.getDefaultInstance())
                .getQuizIdsList();
    }
}
