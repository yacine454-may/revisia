package dev.revisia.quiz.service;

import dev.revisia.common.error.ApiException;
import dev.revisia.quiz.domain.Choice;
import dev.revisia.quiz.dto.QuizInputs.ChoiceInput;
import dev.revisia.quiz.dto.QuizInputs.QuestionInput;
import dev.revisia.quiz.seed.QuizSeederAccess;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionRulesTest {

    private static QuestionInput q(String statement, ChoiceInput... choices) {
        return new QuestionInput(statement, "expl", List.of(choices));
    }

    @Test
    void acceptsValidQuestion() {
        assertThatCode(() -> QuestionRules.validate(q("2+2 ?",
                new ChoiceInput("4", true), new ChoiceInput("5", false)))).doesNotThrowAnyException();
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
    void seedQuestionsAreAllValidAndCorrectAnswerIsWellPlaced() {
        QuizSeederAccess.allQuestions().forEach(q -> {
            List<Choice> choices = QuizSeederAccess.choices(q);
            assertThat(choices.stream().filter(Choice::isCorrect)).hasSize(1);
            assertThat(choices.get(QuizSeederAccess.correctIndex(q)).isCorrect()).isTrue();
            assertThat(choices.get(QuizSeederAccess.correctIndex(q)).getText()).isEqualTo(QuizSeederAccess.firstAnswer(q));
            QuestionRules.validate(new QuestionInput(QuizSeederAccess.statement(q), "e",
                    choices.stream().map(c -> new ChoiceInput(c.getText(), c.isCorrect())).toList()));
        });
    }
}
