package dev.revisia.course;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * [BACKEND - service métier] course-service : cours déposés par les enseignants (PDF + image de couverture).
 * Le texte du PDF est extrait au dépôt (PDFBox) et fourni à quiz-service pour la génération IA.
 * Base : coursedb. Via la gateway : /api/courses/**, /api/media/covers/**.
 * Interne (non routé par la gateway) : /internal/courses/{id}/text.
 */
// [EXPLICATION] COURSE-SERVICE (port 8082, base coursedb) : les COURS. L'enseignant dépose un PDF,
// le service en extrait le texte (PDFBox) et le garde pour que l'IA puisse en tirer un quiz.
// Dossiers : web/ (URL), service/ (logique), repository/ (base), domain/ (table courses), client/ (appels
// vers quiz-service), seed/ (démo).
@SpringBootApplication
public class CourseServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourseServiceApplication.class, args);
    }
}
