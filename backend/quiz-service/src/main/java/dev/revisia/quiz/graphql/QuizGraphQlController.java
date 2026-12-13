package dev.revisia.quiz.graphql;

import dev.revisia.common.security.CurrentUser;
import dev.revisia.quiz.dto.QuizInputs.QuestionInput;
import dev.revisia.quiz.dto.QuizViews.QuizSummary;
import dev.revisia.quiz.dto.QuizViews.TeacherQuestion;
import dev.revisia.quiz.dto.QuizViews.TeacherQuiz;
import dev.revisia.quiz.service.QuizService;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

/**
 * GraphQL (/graphql, schéma dans resources/graphql/quiz.graphqls) : RELECTURE d'un brouillon.
 * Pourquoi GraphQL ici : l'écran de relecture manipule une structure imbriquée (quiz > questions > choix)
 * et enchaîne de petites modifications ; le frontend demande exactement les champs qu'il affiche,
 * en une seule requête, et chaque mutation renvoie l'objet modifié.
 */
// [EXPLICATION] CONTRÔLEUR GRAPHQL (/graphql) utilisé par la page de RELECTURE.
// Le schéma (les types et opérations possibles) est dans resources/graphql/quiz.graphqls.
// @QueryMapping = lecture (query), @MutationMapping = modification (mutation). Le nom de la méthode = le nom
// dans le schéma.
@Controller
public class QuizGraphQlController {

    private final QuizService quizService;

    public QuizGraphQlController(QuizService quizService) {
        this.quizService = quizService;
    }

    // [EXPLICATION] query quiz(id) : le brouillon complet avec ses questions et les bonnes réponses.
    // @ContextValue CurrentUser : l'utilisateur du JWT (mis dans le contexte par GraphQlSecurityConfig).
    @QueryMapping
    public TeacherQuiz quiz(@ContextValue CurrentUser currentUser, @Argument long id) {
        return quizService.teacherQuiz(currentUser, id);
    }

    @QueryMapping
    public List<QuizSummary> myQuizzes(@ContextValue CurrentUser currentUser) {
        return quizService.mine(currentUser);
    }

    // [EXPLICATION] mutation updateQuestion(id, input) : modifier une question.
    @MutationMapping
    public TeacherQuestion updateQuestion(@ContextValue CurrentUser currentUser, @Argument long id,
                                          @Argument QuestionInput input) {
        return quizService.updateQuestion(currentUser, id, input);
    }

    @MutationMapping
    public TeacherQuestion addQuestion(@ContextValue CurrentUser currentUser, @Argument long quizId,
                                       @Argument QuestionInput input) {
        return quizService.addQuestion(currentUser, quizId, input);
    }

    @MutationMapping
    public boolean deleteQuestion(@ContextValue CurrentUser currentUser, @Argument long id) {
        return quizService.deleteQuestion(currentUser, id);
    }

    @MutationMapping
    public TeacherQuiz renameQuiz(@ContextValue CurrentUser currentUser, @Argument long id, @Argument String title) {
        return quizService.rename(currentUser, id, title);
    }
}
