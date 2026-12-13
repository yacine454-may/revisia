package dev.revisia.ai.service;

import dev.revisia.ai.dto.GeneratedQuestion;
import dev.revisia.ai.dto.GeneratedQuiz;
import dev.revisia.ai.dto.QuizGenerationRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.stereotype.Service;

import java.util.List;

/** Génère un QCM à partir du texte d'un cours, en sortie structurée (JSON -> records). */
// [EXPLICATION] GÉNÉRATION D'UN QUIZ PAR L'IA : c'est le cœur de l'IA de RévisIA.
@Service
public class QuizGenerationService {

    private static final Logger log = LoggerFactory.getLogger(QuizGenerationService.class);
    static final int CHOICES_PER_QUESTION = 4;
    static final int MAX_ATTEMPTS = 2;

    private final ChatClient chatClient;
    private final TextLimiter textLimiter;

    public QuizGenerationService(ChatClient chatClient, TextLimiter textLimiter) {
        this.chatClient = chatClient;
        this.textLimiter = textLimiter;
    }

    // [EXPLICATION] Étapes : 1) couper le cours s'il est trop long ; 2) écrire le PROMPT ;
    // 3) appeler le modèle et récupérer un JSON structuré ; 4) écarter les questions mal formées.
    public GeneratedQuiz generate(QuizGenerationRequest request) {
        String course = textLimiter.limit(request.text());
        // [EXPLICATION] Le PROMPT (le message envoyé à l'IA) : nombre de questions, langue, difficulté,
        // règles, puis le texte du cours entre <<< et >>>.
        // Les %d et %s sont remplacés par les vraies valeurs grâce à .formatted(...).
        String prompt = """
                Génère un quiz de %d questions à choix multiple à partir du cours ci-dessous.
                Contraintes :
                - Langue : %s.
                - Difficulté : %s.
                - Chaque question a exactement %d propositions distinctes et une seule bonne réponse.
                - correctIndex est l'index (0 à %d) de la bonne réponse dans choices ; varie sa position.
                - explanation justifie la bonne réponse en une ou deux phrases, en s'appuyant sur le cours.
                - title est un titre court pour le quiz.
                - N'utilise que les informations du cours.

                COURS :
                <<<
                %s
                >>>
                """.formatted(request.questionCount(), request.language(), request.difficulty().description(),
                CHOICES_PER_QUESTION, CHOICES_PER_QUESTION - 1, course);

        // Le modèle peut parfois renvoyer un JSON invalide ou un quiz vide : une seconde tentative suffit en général.
        AiGenerationException lastError = null;
        // [EXPLICATION] Si la réponse de l'IA est inutilisable, on réessaie une 2e fois.
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return sanitize(callModel(prompt), request.questionCount());
            } catch (AiGenerationException e) {
                lastError = e;
                log.warn("Tentative {}/{} de génération inexploitable : {}", attempt, MAX_ATTEMPTS, e.getMessage());
            }
        }
        throw lastError;
    }

    private GeneratedQuiz callModel(String prompt) {
        try {
            // [EXPLICATION] L'APPEL À L'IA. .entity(GeneratedQuiz.class) : Spring AI demande un JSON de cette
            // forme
            // au modèle et le transforme directement en objet Java (sortie structurée).
            return chatClient.prompt().user(prompt).call().entity(GeneratedQuiz.class);
        } catch (NonTransientAiException | TransientAiException e) {
            throw e; // erreur côté OpenAI (clé, quota, indisponibilité) : gérée par le handler global
        } catch (RuntimeException e) {
            throw new AiGenerationException("La réponse de l'IA n'a pas pu être interprétée.", e);
        }
    }

    /** Écarte les questions mal formées et limite au nombre demandé. */
    // [EXPLICATION] Nettoyage : garde seulement les questions valides, pas plus que le nombre demandé.
    GeneratedQuiz sanitize(GeneratedQuiz raw, int maxQuestions) {
        if (raw == null || raw.questions() == null) {
            throw new AiGenerationException("L'IA n'a renvoyé aucune question.");
        }
        List<GeneratedQuestion> valid = raw.questions().stream()
                .filter(QuizGenerationService::isValid)
                .limit(maxQuestions)
                .toList();
        int rejected = raw.questions().size() - valid.size();
        if (rejected > 0) {
            log.warn("{} question(s) écartée(s) (mal formées ou en trop)", rejected);
        }
        if (valid.isEmpty()) {
            throw new AiGenerationException("L'IA n'a renvoyé aucune question valide.");
        }
        String title = raw.title() == null || raw.title().isBlank() ? "Quiz" : raw.title().strip();
        return new GeneratedQuiz(title, valid);
    }

    // [EXPLICATION] Question valide = énoncé non vide, exactement 4 choix différents et non vides, bon index
    // de réponse.
    private static boolean isValid(GeneratedQuestion q) {
        return q != null
                && q.statement() != null && !q.statement().isBlank()
                && q.choices() != null && q.choices().size() == CHOICES_PER_QUESTION
                && q.choices().stream().allMatch(c -> c != null && !c.isBlank())
                && q.choices().stream().distinct().count() == CHOICES_PER_QUESTION
                && q.correctIndex() >= 0 && q.correctIndex() < CHOICES_PER_QUESTION;
    }
}
