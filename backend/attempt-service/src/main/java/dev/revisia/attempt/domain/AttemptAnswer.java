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

/** Réponse donnée à une question. choiceId null = question laissée sans réponse (comptée fausse). */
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

    private boolean correct;

    protected AttemptAnswer() {
    }

    public AttemptAnswer(Long questionId, Long choiceId, boolean correct) {
        this.questionId = questionId;
        this.choiceId = choiceId;
        this.correct = correct;
    }

    void attachTo(Attempt attempt) {
        this.attempt = attempt;
    }

    public Long getId() { return id; }
    public Long getQuestionId() { return questionId; }
    public Long getChoiceId() { return choiceId; }
    public boolean isCorrect() { return correct; }
}
