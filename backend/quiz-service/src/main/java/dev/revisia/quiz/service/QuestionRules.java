package dev.revisia.quiz.service;

import dev.revisia.common.error.ApiException;
import dev.revisia.quiz.domain.Choice;
import dev.revisia.quiz.domain.QuestionType;
import dev.revisia.quiz.dto.QuizInputs.ChoiceInput;
import dev.revisia.quiz.dto.QuizInputs.QuestionInput;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Règles de validité d'une question, selon son type. Testées dans QuestionRulesTest. */
// [EXPLICATION] RÈGLES d'une question valide : énoncé rempli, 2 à 6 réponses, pas de doublon,
// le bon nombre de bonnes réponses selon le type. Utilisées pour les questions de l'IA ET celles de
// l'enseignant.
public final class QuestionRules {

    public static final int MIN_CHOICES = 2;
    public static final int MAX_CHOICES = 6;

    private QuestionRules() {
    }

    public static void validate(QuestionInput input) {
        if (input == null || input.statement() == null || input.statement().isBlank()) {
            throw ApiException.badRequest("L'énoncé de la question est obligatoire.");
        }
        List<ChoiceInput> choices = input.choices();
        if (input.type() == QuestionType.TRUE_FALSE) {
            if (choices == null || choices.size() != 2) {
                throw ApiException.badRequest("Une question Vrai/Faux a exactement 2 réponses.");
            }
        } else if (choices == null || choices.size() < MIN_CHOICES || choices.size() > MAX_CHOICES) {
            throw ApiException.badRequest("Une question doit avoir entre " + MIN_CHOICES + " et " + MAX_CHOICES + " réponses.");
        }
        Set<String> seen = new HashSet<>();
        for (ChoiceInput c : choices) {
            if (c == null || c.text() == null || c.text().isBlank()) {
                throw ApiException.badRequest("Une réponse ne peut pas être vide.");
            }
            if (!seen.add(c.text().strip().toLowerCase())) {
                throw ApiException.badRequest("Deux réponses sont identiques : « " + c.text().strip() + " ».");
            }
        }
        long correct = choices.stream().filter(ChoiceInput::correct).count();
        if (input.type() == QuestionType.MULTIPLE_CHOICE) {
            if (correct < 1) throw ApiException.badRequest("Il faut au moins une bonne réponse.");
        } else if (correct != 1) {
            throw ApiException.badRequest("Il faut exactement une bonne réponse (actuellement : " + correct + ").");
        }
    }

    public static List<Choice> toChoices(QuestionInput input) {
        return input.choices().stream().map(c -> new Choice(c.text().strip(), c.correct())).toList();
    }
}
