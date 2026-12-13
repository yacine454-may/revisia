package dev.revisia.quiz.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.List;

// [EXPLICATION] ENTITÉ = la table « questions ». Une question appartient à un quiz et a plusieurs choix de
// réponse.
@Entity
@Table(name = "questions")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // [EXPLICATION] Relation N → 1 : plusieurs questions pour un quiz (colonne quiz_id = clé étrangère).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quiz_id")
    private Quiz quiz;

    /** Stocké en texte (VARCHAR) : on peut ajouter un type sans modifier la colonne. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 24)
    private QuestionType type = QuestionType.SINGLE_CHOICE;

    @Column(nullable = false, length = 1000)
    private String statement;

    @Column(length = 2000)
    private String explanation;

    /** Image illustrant la question (multimédia), facultative. */
    private String imageFile;

    private int position;

    /** true = proposée par l'IA ; false = écrite ou ajoutée par l'enseignant. */
    // [EXPLICATION] true si l'IA l'a proposée, false si l'enseignant l'a écrite (affiché dans la relecture).
    private boolean aiGenerated;

    // [EXPLICATION] Une question a plusieurs choix (table choices).
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<Choice> choices = new ArrayList<>();

    protected Question() {
    }

    public Question(String statement, String explanation, boolean aiGenerated) {
        this.statement = statement;
        this.explanation = explanation;
        this.aiGenerated = aiGenerated;
    }

    void attachTo(Quiz quiz, int position) {
        this.quiz = quiz;
        this.position = position;
    }

    /** Remplace tous les choix (édition de la question). */
    public void replaceChoices(List<Choice> newChoices) {
        choices.clear();
        for (int i = 0; i < newChoices.size(); i++) {
            newChoices.get(i).attachTo(this, i);
            choices.add(newChoices.get(i));
        }
    }

    public Long getId() { return id; }
    public Quiz getQuiz() { return quiz; }
    public QuestionType getType() { return type; }
    public String getStatement() { return statement; }
    public String getExplanation() { return explanation; }
    public String getImageFile() { return imageFile; }
    public int getPosition() { return position; }
    public boolean isAiGenerated() { return aiGenerated; }
    public List<Choice> getChoices() { return choices; }

    public void setStatement(String statement) { this.statement = statement; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public void setImageFile(String imageFile) { this.imageFile = imageFile; }
    public void setType(QuestionType type) { this.type = type; }
    void setPosition(int position) { this.position = position; }
}
