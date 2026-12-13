package dev.revisia.quiz.service;

import dev.revisia.quiz.dto.QuizViews.QuizSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Notifications temps réel des enseignants par SSE (Server-Sent Events) : le navigateur garde une connexion
 * ouverte sur GET /api/quizzes/events et reçoit un événement "quiz-status" quand un brouillon est prêt.
 * SSE plutôt que WebSocket : le flux est à sens unique (serveur → navigateur), c'est du HTTP simple.
 */
// [EXPLICATION] NOTIFICATIONS EN TEMPS RÉEL par SSE (Server-Sent Events).
// Le navigateur de l'enseignant garde une connexion ouverte (GET /api/quizzes/events) ;
// le serveur y écrit un message dès qu'un brouillon est prêt. Côté frontend : core/sse.ts et
// core/notifications.ts.
@Component
public class NotificationHub {

    private static final Logger log = LoggerFactory.getLogger(NotificationHub.class);
    private static final long TIMEOUT_MS = Duration.ofMinutes(30).toMillis();

    /** Connexions ouvertes, par id d'enseignant (plusieurs onglets possibles). */
    // [EXPLICATION] Les connexions ouvertes, rangées par id d'enseignant (un enseignant peut avoir plusieurs
    // onglets).
    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    // [EXPLICATION] Un enseignant se connecte au flux : on garde sa connexion et on envoie « connected ».
    public SseEmitter subscribe(long teacherId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        List<SseEmitter> list = emitters.computeIfAbsent(teacherId, id -> new CopyOnWriteArrayList<>());
        list.add(emitter);
        Runnable remove = () -> list.remove(emitter);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());
        send(emitter, SseEmitter.event().name("connected").data("ok"));
        return emitter;
    }

    // [EXPLICATION] Envoie l'événement « quiz-status » (le quiz mis à jour) à tous les onglets de
    // l'enseignant.
    public void quizStatusChanged(long teacherId, QuizSummary quiz) {
        if (quiz == null) return; // quiz supprimé pendant la génération
        for (SseEmitter emitter : emitters.getOrDefault(teacherId, List.of())) {
            send(emitter, SseEmitter.event().name("quiz-status").data(quiz));
        }
    }

    /** Commentaire SSE toutes les 25 s : évite que les proxys ferment une connexion inactive. */
    // [EXPLICATION] Toutes les 25 s, un petit « ping » pour que la connexion ne soit pas coupée.
    @Scheduled(fixedRate = 25_000)
    void heartbeat() {
        emitters.values().forEach(list -> list.forEach(e -> send(e, SseEmitter.event().comment("ping"))));
    }

    private void send(SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException e) {
            log.debug("Connexion SSE fermée : {}", e.getMessage());
            emitter.completeWithError(e);
        }
    }
}
