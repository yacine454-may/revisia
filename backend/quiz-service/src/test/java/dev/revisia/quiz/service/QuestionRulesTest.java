package dev.revisia.quiz.service;

import dev.revisia.common.error.ApiException;
import dev.revisia.quiz.domain.Choice;
import dev.revisia.quiz.domain.QuestionType;
import dev.revisia.quiz.dto.QuizInputs.ChoiceInput;
import dev.revisia.quiz.dto.QuizInputs.QuestionInput;
import dev.revisia.quiz.seed.QuizSeederAccess;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// [EXPLICATION] TEST UNITAIRE des règles d'une question (questions valides acceptées, invalides refusées).
class QuestionRulesTest {

    private static QuestionInput q(String statement, ChoiceInput... choices) {
        return typed(QuestionType.SINGLE_CHOICE, statement, choices);
    }

    private static QuestionInput typed(QuestionType type, String statement, ChoiceInput... choices) {
        return new QuestionInput(statement, "expl", List.of(choices), type);
    }

    @Test
    void acceptsValidQuestion() {
        assertThatCode(() -> QuestionRules.validate(q("2+2 ?",
                new ChoiceInput("4", true), new ChoiceInput("5", false)))).doesNotThrowAnyException();
    }

    @Test
    void typeDefaultsToSingleChoice() {
        assertThat(new QuestionInput("x", null, List.of(), null).type()).isEqualTo(QuestionType.SINGLE_CHOICE);
    }

    @Test
    void rejectsInvalidQuestions() {
        assertThatThrownBy(() -> QuestionRules.validate(q(" ", new ChoiceInput("a", true), new ChoiceInput("b", false))))
                .isInstanceOf(ApiException.class).hasMessageContaining("énoncé");
        assertThatThrownBy(() -> QuestionRules.validate(q("x", new ChoiceInput("a", true))))
                .isInstanceOf(ApiException.class).hasMessageContaining("entre 2 et 6");
        assertThatThrownBy(() -> QuestionRules.validate(q("x", new ChoiceInput("a", true), new ChoiceInput("b", true))))
                .isInstanceOf(ApiException.class).hasMessageContaining("exactement une");
        assertThatThrownBy(() -> QuestionRules.validate(q("x", new ChoiceInput("a", false), new ChoiceInput("b", false))))
                .isInstanceOf(ApiException.class).hasMessageContaining("exactement une");
        assertThatThrownBy(() -> QuestionRules.validate(q("x", new ChoiceInput("A", true), new ChoiceInput(" a ", false))))
                .isInstanceOf(ApiException.class).hasMessageContaining("identiques");
    }

    @Test
    void multipleChoiceAcceptsSeveralCorrectAnswers() {
        assertThatCode(() -> QuestionRules.validate(typed(QuestionType.MULTIPLE_CHOICE, "Nombres pairs ?",
                new ChoiceInput("2", true), new ChoiceInput("3", false), new ChoiceInput("4", true)))).doesNotThrowAnyException();
        assertThatThrownBy(() -> QuestionRules.validate(typed(QuestionType.MULTIPLE_CHOICE, "x",
                new ChoiceInput("a", false), new ChoiceInput("b", false))))
                .isInstanceOf(ApiException.class).hasMessageContaining("au moins une");
    }

    @Test
    void trueFalseNeedsExactlyTwoAnswers() {
        assertThatCode(() -> QuestionRules.validate(typed(QuestionType.TRUE_FALSE, "La Terre est ronde.",
                new ChoiceInput("Vrai", true), new ChoiceInput("Faux", false)))).doesNotThrowAnyException();
        assertThatThrownBy(() -> QuestionRules.validate(typed(QuestionType.TRUE_FALSE, "x",
                new ChoiceInput("Vrai", true), new ChoiceInput("Faux", false), new ChoiceInput("Peut-être", false))))
                .isInstanceOf(ApiException.class).hasMessageContaining("exactement 2");
        assertThatThrownBy(() -> QuestionRules.validate(typed(QuestionType.TRUE_FALSE, "x",
                new ChoiceInput("Vrai", true), new ChoiceInput("Faux", true))))
                .isInstanceOf(ApiException.class).hasMessageContaining("exactement une");
    }

    @Test
    void seedQuestionsAreAllValidAndCorrectAnswerIsWellPlaced() {
        QuizSeederAccess.allQuestions().forEach(q -> {
            List<Choice> choices = QuizSeederAccess.choices(q);
            assertThat(choices.stream().filter(Choice::isCorrect)).hasSize(1);
            assertThat(choices.get(QuizSeederAccess.correctIndex(q)).isCorrect()).isTrue();
            assertThat(choices.get(QuizSeederAccess.correctIndex(q)).getText()).isEqualTo(QuizSeederAccess.firstAnswer(q));
            QuestionRules.validate(new QuestionInput(QuizSeederAccess.statement(q), "e",
                    choices.stream().map(c -> new ChoiceInput(c.getText(), c.isCorrect())).toList(), null));
        });
    }
}
