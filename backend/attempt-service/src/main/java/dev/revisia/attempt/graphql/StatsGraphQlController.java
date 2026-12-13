package dev.revisia.attempt.graphql;

import dev.revisia.attempt.service.StatsService;
import dev.revisia.attempt.service.StatsService.QuizStats;
import dev.revisia.common.security.CurrentUser;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.ContextValue;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

/**
 * GraphQL (/api/stats/graphql) : TABLEAU DE BORD. Pourquoi GraphQL : un même écran combine plusieurs
 * indicateurs (moyenne, histogramme, questions ratées...) et la vue liste n'a besoin que de quelques champs ;
 * le frontend choisit les champs voulus au lieu de multiplier les routes REST.
 * Ajouter une statistique = ajouter un champ dans le schéma + dans QuizStats.
 */
// [EXPLICATION] CONTRÔLEUR GRAPHQL des STATISTIQUES (/api/stats/graphql). Schéma :
// resources/graphql/stats.graphqls.
// Utilisé par les pages enseignant Tableau de bord et Bulletins.
@Controller
public class StatsGraphQlController {

    private final StatsService statsService;

    public StatsGraphQlController(StatsService statsService) {
        this.statsService = statsService;
    }

    // [EXPLICATION] query quizStats(quizId) : moyenne, meilleure et plus basse note, histogramme, questions
    // les plus ratées.
    @QueryMapping
    public QuizStats quizStats(@ContextValue CurrentUser currentUser, @Argument long quizId) {
        return statsService.quizStats(currentUser, quizId);
    }

    @QueryMapping
    public List<QuizStats> quizzesStats(@ContextValue CurrentUser currentUser, @Argument List<Long> quizIds) {
        return quizIds.stream().map(id -> statsService.quizStats(currentUser, id)).toList();
    }

    /** Bulletins : pour chaque étudiant, ses notes aux quiz donnés et sa moyenne. */
    // [EXPLICATION] query bulletins(quizIds) : pour chaque étudiant, ses notes et sa moyenne.
    @QueryMapping
    public List<StatsService.StudentBulletin> bulletins(@ContextValue CurrentUser currentUser, @Argument List<Long> quizIds) {
        return statsService.bulletins(currentUser, quizIds);
    }
}
