package dev.revisia.course;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * [BACKEND - service métier] course-service : cours déposés par les enseignants (PDF + image de couverture).
 * Le texte du PDF est extrait au dépôt (PDFBox) et fourni à quiz-service pour la génération IA.
 * Base : coursedb. Via la gateway : /api/courses/**, /api/media/covers/**.
 * Interne (non routé par la gateway) : /internal/courses/{id}/text.
 */
@SpringBootApplication
public class CourseServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourseServiceApplication.class, args);
    }
}
