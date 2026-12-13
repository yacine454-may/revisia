package dev.revisia.attempt.service;

import dev.revisia.attempt.domain.Attempt;
import dev.revisia.attempt.domain.AttemptAnswer;
import dev.revisia.attempt.dto.AttemptDtos.AnswerInput;
import dev.revisia.common.error.ApiException;
import dev.revisia.grpc.quiz.AnswerKey;
import dev.revisia.grpc.quiz.ChoiceInfo;
import dev.revisia.grpc.quiz.QuestionKey;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// [EXPLICATION] TEST UNITAIRE de la correction (Grader) et des statistiques (StatsService), sur un petit quiz
// inventé.
class GraderAndStatsTest {

    /** Quiz de 2 questions : Q10 (bonne réponse 101), Q20 (bonne réponse 202). */
    private static final AnswerKey KEY = AnswerKey.newBuilder().setQuizId(1).setTitle("T").setTeacherId(1).setPublished(true)
            .addQuestions(question(10, 101, 100, 101))
            .addQuestions(question(20, 202, 201, 202))
            .build();

    private static QuestionKey question(long id, long correct, long... choices) {
        QuestionKey.Builder b = QuestionKey.newBuilder().setQuestionId(id).setStatement("Q" + id).setCorrectChoiceId(correct);
        for (long c : choices) b.addChoices(ChoiceInfo.newBuilder().setChoiceId(c).setText("c" + c));
        return b.build();
    }

    private static Attempt attempt(List<AnswerInput> answers) {
        Attempt a = new Attempt(1L, 4L, "T");
        Grader.grade(KEY, answers).forEach(a::addAnswer);
        return a;
    }

    @Test
    void gradesAllQuestionsAndCountsMissingAsWrong() {
        Attempt a = attempt(List.of(new AnswerInput(10L, 101L)));
        assertThat(a.getScore()).isEqualTo(1);
        assertThat(a.getTotal()).isEqualTo(2);
        assertThat(a.grade20()).isEqualTo(10.0);
        assertThat(a.getAnswers()).extracting(AttemptAnswer::getChoiceId).containsExactly(101L, null);
    }

    @Test
    void rejectsForeignQuestionsOrChoices() {
        assertThatThrownBy(() -> Grader.grade(KEY, List.of(new AnswerInput(99L, 1L)))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> Grader.grade(KEY, List.of(new AnswerInput(10L, 202L)))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> Grader.grade(KEY, List.of(new AnswerInput(10L, 101L), new AnswerInput(10L, 100L))))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void multipleChoiceNeedsExactlyTheCorrectAnswers() {
        QuestionKey multi = QuestionKey.newBuilder().setQuestionId(30).setStatement("Q30").setType("MULTIPLE_CHOICE")
                .setCorrectChoiceId(301).addCorrectChoiceIds(301).addCorrectChoiceIds(303)
                .addChoices(ChoiceInfo.newBuilder().setChoiceId(301).setText("a"))
                .addChoices(ChoiceInfo.newBuilder().setChoiceId(302).setText("b"))
                .addChoices(ChoiceInfo.newBuilder().setChoiceId(303).setText("c")).build();
        AnswerKey key = AnswerKey.newBuilder().setQuizId(2).setTitle("M").setTeacherId(1).setPublished(true).addQuestions(multi).build();

        assertThat(Grader.grade(key, List.of(new AnswerInput(30L, null, List.of(303L, 301L)))).get(0).isCorrect()).isTrue();
        assertThat(Grader.grade(key, List.of(new AnswerInput(30L, null, List.of(301L)))).get(0).isCorrect()).isFalse();
        assertThat(Grader.grade(key, List.of(new AnswerInput(30L, null, List.of(301L, 302L, 303L)))).get(0).isCorrect()).isFalse();
        assertThat(Grader.grade(key, List.of(new AnswerInput(30L, null, List.of(301L, 303L)))).get(0).getChosenIds())
                .containsExactly(301L, 303L);
        // Une question à une seule réponse refuse plusieurs réponses cochées.
        assertThatThrownBy(() -> Grader.grade(KEY, List.of(new AnswerInput(10L, null, List.of(100L, 101L)))))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void bulletinGroupsGradesByStudent() {
        Attempt a1 = new Attempt(1L, 4L, "Quiz 1");
        Grader.grade(KEY, List.of(new AnswerInput(10L, 101L), new AnswerInput(20L, 202L))).forEach(a1::addAnswer); // 20/20
        Attempt a2 = new Attempt(2L, 4L, "Quiz 2");
        Grader.grade(KEY, List.of(new AnswerInput(10L, 101L))).forEach(a2::addAnswer);                           // 10/20
        Attempt a3 = new Attempt(1L, 5L, "Quiz 1");
        Grader.grade(KEY, List.of()).forEach(a3::addAnswer);                                                      // 0/20

        List<StatsService.StudentBulletin> bulletins = StatsService.bulletinsOf(List.of(a1, a2, a3));

        assertThat(bulletins).extracting(StatsService.StudentBulletin::studentId).containsExactly(4L, 5L);
        assertThat(bulletins.get(0).average()).isEqualTo(15.0);
        assertThat(bulletins.get(0).grades()).extracting(StatsService.Grade::quizTitle).containsExactly("Quiz 1", "Quiz 2");
        assertThat(bulletins.get(1).average()).isZero();
    }

    @Test
    void computesDashboardStats() {
        List<Attempt> list = List.of(
                attempt(List.of(new AnswerInput(10L, 101L), new AnswerInput(20L, 202L))), // 20/20
                attempt(List.of(new AnswerInput(10L, 101L), new AnswerInput(20L, 201L))), // 10/20
                attempt(List.of(new AnswerInput(10L, 100L), new AnswerInput(20L, 201L)))); // 0/20

        StatsService.QuizStats s = StatsService.compute(KEY, list);

        assertThat(s.attemptCount()).isEqualTo(3);
        assertThat(s.averageGrade20()).isEqualTo(10.0);
        assertThat(s.distribution()).extracting(StatsService.GradeBucket::count).containsExactly(1, 0, 1, 0, 1);
        assertThat(s.mostMissed().get(0).questionId()).isEqualTo(20L); // ratée 2 fois sur 3
        assertThat(s.mostMissed().get(0).missRate()).isEqualTo(66.7);
    }

    @Test
    void emptyQuizHasZeroStats() {
        StatsService.QuizStats s = StatsService.compute(KEY, List.of());
        assertThat(s.attemptCount()).isZero();
        assertThat(s.averageGrade20()).isZero();
        assertThat(s.mostMissed()).isEmpty();
    }
}
