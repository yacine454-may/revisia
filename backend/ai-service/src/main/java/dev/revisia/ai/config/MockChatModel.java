package dev.revisia.ai.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PLAN B hors ligne (profil Spring "mock") : remplace OpenAI par un faux modèle déterministe.
 * Le reste de l'application ne change pas (même ChatClient, même JSON structuré, même streaming).
 * - génération : une question par phrase du cours (« laquelle de ces affirmations figure dans le cours ? ») ;
 * - explication : texte générique diffusé mot par mot.
 * Lancement : --spring.profiles.active=mock
 */
// [EXPLICATION] FAUX MODÈLE D'IA (plan B) : actif seulement avec le profil « mock » (start-all.ps1 -Mock).
// Il ne contacte aucun serveur : il fabrique un quiz à partir des phrases du cours.
// Utile pour une démo sans Internet ou sans clé d'API ; le reste de l'application ne voit pas la différence.
@Component
@Profile("mock")
public class MockChatModel implements ChatModel {

    private static final Pattern COUNT = Pattern.compile("quiz de (\\d+) questions");
    private static final Pattern COURSE = Pattern.compile("<<<\\s*(.*?)\\s*>>>", Pattern.DOTALL);
    private static final List<String> DISTRACTORS = List.of(
            "Le cours n'aborde pas ce point.",
            "Cette affirmation est contredite par le cours.",
            "Aucune des autres propositions n'est correcte.");

    private final ObjectMapper json = new ObjectMapper();

    @Override
    // [EXPLICATION] Réponse en une fois : un quiz en JSON (si on demande un quiz) ou une explication.
    public ChatResponse call(Prompt prompt) {
        String text = prompt.getContents();
        return response(text.contains("Génère un quiz") ? quizJson(text) : explanation(text));
    }

    @Override
    // [EXPLICATION] Réponse en streaming : l'explication est envoyée mot par mot (40 ms entre chaque).
    public Flux<ChatResponse> stream(Prompt prompt) {
        String[] words = explanation(prompt.getContents()).split("(?<= )");
        return Flux.fromArray(words).delayElements(Duration.ofMillis(40)).map(this::response);
    }

    private ChatResponse response(String content) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content))));
    }

    private String quizJson(String prompt) {
        Matcher countMatcher = COUNT.matcher(prompt);
        int count = countMatcher.find() ? Integer.parseInt(countMatcher.group(1)) : 5;
        Matcher courseMatcher = COURSE.matcher(prompt);
        String course = courseMatcher.find() ? courseMatcher.group(1) : prompt;

        List<String> sentences = Arrays.stream(course.replaceAll("\\s+", " ").split("(?<=[.!?])\\s+"))
                .map(String::strip)
                .filter(s -> s.length() > 30)
                .map(s -> s.length() > 180 ? s.substring(0, 177) + "..." : s)
                .distinct()
                .toList();
        List<Map<String, Object>> questions = new ArrayList<>();
        for (int i = 0; i < Math.min(count, sentences.size()); i++) {
            int correct = i % 4;
            List<String> choices = new ArrayList<>(DISTRACTORS);
            choices.add(correct, sentences.get(i));
            Map<String, Object> q = new LinkedHashMap<>();
            q.put("statement", "Laquelle de ces affirmations figure dans le cours ? (mode hors ligne)");
            q.put("choices", choices);
            q.put("correctIndex", correct);
            q.put("explanation", "Cette phrase est extraite du cours. Quiz généré sans IA (profil mock).");
            questions.add(q);
        }
        try {
            return json.writeValueAsString(Map.of("title", "Quiz de révision (hors ligne)", "questions", questions));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private String explanation(String prompt) {
        return "Mode hors ligne : voici une démarche pour comprendre cette question. "
                + "Relis d'abord l'énoncé et repère le mot-clé principal. "
                + "Retrouve ensuite le passage du cours qui le définit, puis compare chaque proposition avec ce passage : "
                + "la bonne réponse est celle qui reprend exactement l'idée du cours. "
                + "Enfin, reformule l'explication avec tes propres mots pour mieux la retenir.";
    }
}
