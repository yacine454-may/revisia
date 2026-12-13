package dev.revisia.course.dto;

import dev.revisia.course.domain.Course;

import java.time.Instant;

/** Vue d'un cours pour le frontend (sans le texte extrait, qui peut être long). */
// [EXPLICATION] JSON d'un cours renvoyé au frontend (sans le texte du PDF, trop long). Contient l'URL de la
// couverture et du PDF.
public record CourseDto(Long id, Long teacherId, String title, String description, int pageCount,
                        String coverUrl, String pdfUrl, Instant createdAt) {

    public static CourseDto from(Course c) {
        String cover = c.getCoverFile() == null ? null : "/api/media/covers/" + c.getCoverFile();
        return new CourseDto(c.getId(), c.getTeacherId(), c.getTitle(), c.getDescription(), c.getPageCount(),
                cover, "/api/courses/" + c.getId() + "/pdf", c.getCreatedAt());
    }
}
