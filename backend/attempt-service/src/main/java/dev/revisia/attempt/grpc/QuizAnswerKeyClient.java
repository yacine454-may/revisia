package dev.revisia.attempt.grpc;

import dev.revisia.common.error.ApiException;
import dev.revisia.grpc.quiz.AnswerKey;
import dev.revisia.grpc.quiz.AnswerKeyRequest;
import dev.revisia.grpc.quiz.ListPublishedRequest;
import dev.revisia.grpc.quiz.QuizAnswerKeyServiceGrpc;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.MetadataUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Client gRPC du corrigé (quiz-service). Le canal "quiz" est configuré dans config-repo/attempt-service.yml
 * (spring.grpc.client.channels.quiz.address). Chaque appel porte le secret interne (métadonnée x-internal-token) :
 * sans lui, quiz-service refuse de donner les bonnes réponses.
 */
// [EXPLICATION] CLIENT gRPC vers quiz-service (port 9093) : demande le CORRIGÉ d'un quiz pour noter une
// tentative.
// Le « stub » est une classe GÉNÉRÉE à partir de grpc-api/src/main/proto/quiz_answer_key.proto.
@Component
public class QuizAnswerKeyClient {

    private static final Metadata.Key<String> TOKEN = Metadata.Key.of("x-internal-token", Metadata.ASCII_STRING_MARSHALLER);

    private final QuizAnswerKeyServiceGrpc.QuizAnswerKeyServiceBlockingStub stub;

    public QuizAnswerKeyClient(GrpcChannelFactory channels, @Value("${revisia.internal.secret}") String internalSecret) {
        Metadata headers = new Metadata();
        // [EXPLICATION] Chaque appel gRPC envoie le secret interne, sinon quiz-service refuse.
        headers.put(TOKEN, internalSecret);
        this.stub = QuizAnswerKeyServiceGrpc.newBlockingStub(channels.createChannel("quiz"))
                .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers));
    }

    // [EXPLICATION] Appel gRPC GetAnswerKey(quizId). Si quiz-service ne répond pas en 5 s : erreur 503 claire
    // (PANNE).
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
