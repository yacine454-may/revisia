package dev.revisia.course.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

// [EXPLICATION] ENTITÉ = la table « courses » de la base coursedb. Un objet Course = un cours déposé.
@Entity
@Table(name = "courses")
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Id de l'enseignant dans user-service (pas de clé étrangère : autre base). */
    @Column(nullable = false)
    // [EXPLICATION] Id de l'enseignant. Il est dans une AUTRE base (userdb), donc pas de clé étrangère :
    // chaque service a sa propre base, ils ne partagent que des ids.
    private Long teacherId;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 1000)
    private String description;

    /** Nom du PDF dans le stockage. */
    @Column(nullable = false)
    // [EXPLICATION] Nom du fichier PDF sur le disque (~/.revisia/storage/pdfs/).
    private String pdfFile;

    /** Texte extrait du PDF au dépôt, envoyé à l'IA lors d'une génération de quiz. */
    @Column(nullable = false, columnDefinition = "text")
    // [EXPLICATION] Le TEXTE du PDF, extrait au dépôt. C'est lui qu'on envoie à l'IA pour générer un quiz.
    private String pdfText;

    private int pageCount;

    /** Image de couverture (multimédia), null = image par défaut côté frontend. */
    private String coverFile;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Course() {
    }

    public Course(Long teacherId, String title, String description, String pdfFile, String pdfText, int pageCount) {
        this.teacherId = teacherId;
        this.title = title;
        this.description = description;
        this.pdfFile = pdfFile;
        this.pdfText = pdfText;
        this.pageCount = pageCount;
    }

    public Long getId() { return id; }
    public Long getTeacherId() { return teacherId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getPdfFile() { return pdfFile; }
    public String getPdfText() { return pdfText; }
    public int getPageCount() { return pageCount; }
    public String getCoverFile() { return coverFile; }
    public Instant getCreatedAt() { return createdAt; }

    public void setCoverFile(String coverFile) { this.coverFile = coverFile; }
    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
}
