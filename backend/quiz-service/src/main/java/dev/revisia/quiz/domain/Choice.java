package dev.revisia.quiz.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// [EXPLICATION] ENTITÉ = la table « choices » : une réponse proposée pour une question.
@Entity
@Table(name = "choices")
public class Choice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id")
    private Question question;

    @Column(nullable = false, length = 500)
    private String text;

    /** Bonne réponse ? JAMAIS envoyé aux étudiants avant la correction. */
    // [EXPLICATION] Est-ce la bonne réponse ? Ce champ n'est JAMAIS envoyé aux étudiants (voir
    // QuizViews.StudentChoice).
    private boolean correct;

    private int position;

    protected Choice() {
    }

    public Choice(String text, boolean correct) {
        this.text = text;
        this.correct = correct;
    }

    void attachTo(Question question, int position) {
        this.question = question;
        this.position = position;
    }

    public Long getId() { return id; }
    public Question getQuestion() { return question; }
    public String getText() { return text; }
    public boolean isCorrect() { return correct; }
    public int getPosition() { return position; }
}
