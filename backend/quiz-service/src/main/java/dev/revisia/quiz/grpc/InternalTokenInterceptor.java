package dev.revisia.quiz.grpc;

import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.grpc.server.GlobalServerInterceptor;
import org.springframework.stereotype.Component;

/**
 * Le serveur gRPC (port 9093) donne les BONNES RÉPONSES des quiz : seul un service qui connaît le secret interne
 * (métadonnée x-internal-token) peut l'appeler. Sans lui, l'appel est refusé (PERMISSION_DENIED).
 */
// [EXPLICATION] SÉCURITÉ du serveur gRPC : chaque appel doit contenir le secret interne (x-internal-token).
// Sinon refus (PERMISSION_DENIED). Seul attempt-service connaît ce secret.
@Component
@GlobalServerInterceptor
public class InternalTokenInterceptor implements ServerInterceptor {

    public static final Metadata.Key<String> TOKEN = Metadata.Key.of("x-internal-token", Metadata.ASCII_STRING_MARSHALLER);

    private final String secret;

    public InternalTokenInterceptor(@Value("${revisia.internal.secret}") String secret) {
        this.secret = secret;
    }

    @Override
    public <Q, R> ServerCall.Listener<Q> interceptCall(ServerCall<Q, R> call, Metadata headers, ServerCallHandler<Q, R> next) {
        if (!secret.equals(headers.get(TOKEN))) {
            call.close(Status.PERMISSION_DENIED.withDescription("Appel interne non autorisé."), new Metadata());
            return new ServerCall.Listener<>() {
            };
        }
        return next.startCall(call, headers);
    }
}
