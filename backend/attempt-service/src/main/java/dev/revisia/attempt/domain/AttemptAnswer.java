package dev.revisia.attempt.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Réponse donnée à une question. Aucune réponse choisie = question laissée vide (comptée fausse).
 * choiceIds : toutes les réponses cochées ("12,15"), utile pour les questions à plusieurs bonnes réponses ;
 * choiceId : la première, gardée pour les questions à une réponse et les tentatives enregistrées avant.
 */
@Entity
@Table(name = "attempt_answers")
public class AttemptAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attempt_id")
    private Attempt attempt;

    @Column(nullable = false)
    private Long questionId;

    private Long choiceId;

    @Column(length = 500)
    private String choiceIds;

    private boolean correct;

    protected AttemptAnswer() {
    }

    public AttemptAnswer(Long questionId, List<Long> chosen, boolean correct) {
        this.questionId = questionId;
        this.choiceId = chosen.isEmpty() ? null : chosen.get(0);
        this.choiceIds = chosen.stream().map(String::valueOf).collect(Collectors.joining(","));
        this.correct = correct;
    }

    /** Une seule réponse (ou null). */
    public AttemptAnswer(Long questionId, Long choiceId, boolean correct) {
        this(questionId, choiceId == null ? List.of() : List.of(choiceId), correct);
    }

    void attachTo(Attempt attempt) {
        this.attempt = attempt;
    }

    /** Toutes les réponses cochées. */
    public List<Long> getChosenIds() {
        if (choiceIds == null || choiceIds.isBlank()) return choiceId == null ? List.of() : List.of(choiceId);
        return Arrays.stream(choiceIds.split(",")).map(Long::valueOf).toList();
    }

    public Long getId() { return id; }
    public Long getQuestionId() { return questionId; }
    public Long getChoiceId() { return choiceId; }
    public boolean isCorrect() { return correct; }
}
