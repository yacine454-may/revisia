package dev.revisia.attempt.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Tentative d'un étudiant sur un quiz. Contrainte d'unicité (quiz, étudiant) : UNE seule tentative par quiz,
 * garantie par la base même en cas de double envoi simultané.
 */
// [EXPLICATION] ENTITÉ = la table « attempts » : une tentative = un étudiant a passé un quiz.
// La contrainte UNIQUE (quizId, studentId) garantit, dans la base elle-même, UNE SEULE tentative par quiz et
// par étudiant.
@Entity
@Table(name = "attempts", uniqueConstraints = @UniqueConstraint(columnNames = {"quizId", "studentId"}))
public class Attempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    // [EXPLICATION] Ids du quiz (quiz-service) et de l'étudiant (user-service) : d'autres bases, donc de
    // simples nombres.
    private Long quizId;

    @Column(nullable = false)
    private Long studentId;

    @Column(nullable = false, length = 200)
    private String quizTitle;

    /** Nombre de bonnes réponses / nombre de questions. */
    // [EXPLICATION] score = nombre de bonnes réponses ; total = nombre de questions.
    private int score;
    private int total;

    @Column(nullable = false)
    private Instant submittedAt = Instant.now();

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AttemptAnswer> answers = new ArrayList<>();

    protected Attempt() {
    }

    public Attempt(Long quizId, Long studentId, String quizTitle) {
        this.quizId = quizId;
        this.studentId = studentId;
        this.quizTitle = quizTitle;
    }

    // [EXPLICATION] Ajoute une réponse corrigée et met à jour le score.
    public void addAnswer(AttemptAnswer answer) {
        answer.attachTo(this);
        answers.add(answer);
        total++;
        if (answer.isCorrect()) score++;
    }

    /** Note sur 20, arrondie au dixième. */
    // [EXPLICATION] Note sur 20, arrondie au dixième (ex. 7 bonnes sur 10 → 14.0).
    public double grade20() {
        return total == 0 ? 0 : Math.round(score * 200.0 / total) / 10.0;
    }

    public Long getId() { return id; }
    public Long getQuizId() { return quizId; }
    public Long getStudentId() { return studentId; }
    public String getQuizTitle() { return quizTitle; }
    public int getScore() { return score; }
    public int getTotal() { return total; }
    public Instant getSubmittedAt() { return submittedAt; }
    public List<AttemptAnswer> getAnswers() { return answers; }

    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
}
