package dev.revisia.quiz.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// [EXPLICATION] ENTITÉ = la table « quizzes » de la base quizdb. Un objet Quiz = un quiz.
@Entity
@Table(name = "quizzes")
public class Quiz {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Cours (course-service) et enseignant (user-service) : simples ids, autres bases. */
    @Column(nullable = false)
    // [EXPLICATION] Id du cours (course-service) et de l'enseignant (user-service) : de simples nombres, car
    // ce sont d'autres bases.
    private Long courseId;

    @Column(nullable = false)
    private Long teacherId;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Difficulty difficulty;

    /** Nombre de questions demandé à l'IA (5 à 20). */
    private int requestedCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    // [EXPLICATION] État du quiz : GENERATING, DRAFT, PUBLISHED ou FAILED (voir QuizStatus.java).
    private QuizStatus status;

    /** Raison de l'échec de génération (statut FAILED). */
    @Column(length = 500)
    private String failureReason;

    // [EXPLICATION] Relation 1 → N : un quiz a plusieurs questions (table questions, colonne quiz_id).
    // cascade ALL : enregistrer ou supprimer le quiz fait pareil pour ses questions.
    @OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<Question> questions = new ArrayList<>();

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    private Instant publishedAt;

    protected Quiz() {
    }

    // [EXPLICATION] Un nouveau quiz commence toujours en GENERATING.
    public Quiz(Long courseId, Long teacherId, String title, Difficulty difficulty, int requestedCount) {
        this.courseId = courseId;
        this.teacherId = teacherId;
        this.title = title;
        this.difficulty = difficulty;
        this.requestedCount = requestedCount;
        this.status = QuizStatus.GENERATING;
    }

    public void addQuestion(Question question) {
        question.attachTo(this, questions.size());
        questions.add(question);
    }

    public void removeQuestion(Question question) {
        questions.remove(question);
        for (int i = 0; i < questions.size(); i++) questions.get(i).setPosition(i);
    }

    public boolean isOwnedBy(long userId) {
        return teacherId.equals(userId);
    }

    public Long getId() { return id; }
    public Long getCourseId() { return courseId; }
    public Long getTeacherId() { return teacherId; }
    public String getTitle() { return title; }
    public Difficulty getDifficulty() { return difficulty; }
    public int getRequestedCount() { return requestedCount; }
    public QuizStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public List<Question> getQuestions() { return questions; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getPublishedAt() { return publishedAt; }

    public void setTitle(String title) { this.title = title; }
    public void setStatus(QuizStatus status) { this.status = status; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
}
