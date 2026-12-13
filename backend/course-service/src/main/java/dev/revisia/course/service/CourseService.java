package dev.revisia.course.service;

import dev.revisia.common.error.ApiException;
import dev.revisia.common.security.CurrentUser;
import dev.revisia.common.storage.FileStorage;
import dev.revisia.course.client.QuizClient;
import dev.revisia.course.domain.Course;
import dev.revisia.course.dto.CourseDto;
import dev.revisia.course.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

// [EXPLICATION] LOGIQUE MÉTIER des cours : dépôt, liste, modification, suppression.
@Service
public class CourseService {

    public static final String PDF_FOLDER = "pdfs";
    public static final String COVER_FOLDER = "covers";

    private final CourseRepository courses;
    private final FileStorage storage;
    private final PdfTextExtractor extractor;
    private final QuizClient quizClient;

    public CourseService(CourseRepository courses, FileStorage storage, PdfTextExtractor extractor, QuizClient quizClient) {
        this.courses = courses;
        this.storage = storage;
        this.extractor = extractor;
        this.quizClient = quizClient;
    }

    /** Modifier le titre et la description d'un de ses cours. */
    @Transactional
    public CourseDto update(CurrentUser teacher, long id, String title, String description) {
        Course course = findOwned(teacher, id);
        if (title == null || title.isBlank()) throw ApiException.badRequest("Le titre est obligatoire.");
        course.setTitle(title.strip());
        course.setDescription(description == null || description.isBlank() ? null : description.strip());
        return CourseDto.from(course);
    }

    /**
     * Supprimer un de ses cours. Refusé si des quiz ont été créés à partir de ce cours (les étudiants ont pu les passer) :
     * l'enseignant supprime d'abord ses brouillons ; un cours qui a des quiz publiés est conservé.
     */
    @Transactional
    // [EXPLICATION] Suppression : on demande d'abord à quiz-service s'il y a des quiz sur ce cours
    // (QuizClient).
    // S'il y en a, refus (409), pour ne pas casser des quiz que les étudiants ont passés.
    public void delete(CurrentUser teacher, long id) {
        Course course = findOwned(teacher, id);
        long quizzes = quizClient.countQuizzes(id);
        if (quizzes > 0) {
            throw ApiException.conflict("Ce cours a " + quizzes + " quiz : supprimez d'abord les brouillons. "
                    + "Un cours dont un quiz est publié ne peut pas être supprimé.");
        }
        courses.delete(course);
        storage.delete(PDF_FOLDER, course.getPdfFile());
        storage.delete(COVER_FOLDER, course.getCoverFile());
    }

    @Transactional(readOnly = true)
    public List<CourseDto> all() {
        return courses.findAllByOrderByCreatedAtDesc().stream().map(CourseDto::from).toList();
    }

    @Transactional(readOnly = true)
    // [EXPLICATION] Les cours de l'enseignant connecté (son id vient du JWT).
    public List<CourseDto> mine(CurrentUser teacher) {
        return courses.findByTeacherIdOrderByCreatedAtDesc(teacher.id()).stream().map(CourseDto::from).toList();
    }

    @Transactional(readOnly = true)
    public CourseDto get(long id) {
        return CourseDto.from(find(id));
    }

    /** Dépôt d'un cours : PDF obligatoire (texte extrait tout de suite), couverture optionnelle. */
    @Transactional
    // [EXPLICATION] DÉPÔT D'UN COURS : vérifie le rôle et le type PDF, extrait le texte,
    // enregistre le fichier sur le disque puis la ligne dans la base.
    public CourseDto create(CurrentUser teacher, String title, String description,
                            MultipartFile pdf, MultipartFile cover) {
        teacher.requireTeacher();
        if (title == null || title.isBlank()) throw ApiException.badRequest("Le titre est obligatoire.");
        if (pdf == null || pdf.isEmpty()) throw ApiException.badRequest("Le PDF du cours est obligatoire.");
        if (!FileStorage.PDF_TYPES.contains(pdf.getContentType())) {
            throw ApiException.badRequest("Le cours doit être un fichier PDF.");
        }
        PdfTextExtractor.Extraction extraction = extractor.extract(bytes(pdf));
        String pdfFile = storage.save(PDF_FOLDER, pdf, FileStorage.PDF_TYPES);

        Course course = new Course(teacher.id(), title.strip(), description, pdfFile,
                extraction.text(), extraction.pageCount());
        if (cover != null && !cover.isEmpty()) {
            course.setCoverFile(storage.save(COVER_FOLDER, cover, FileStorage.IMAGE_TYPES));
        }
        return CourseDto.from(courses.save(course));
    }

    @Transactional
    public CourseDto updateCover(CurrentUser teacher, long id, MultipartFile cover) {
        Course course = findOwned(teacher, id);
        course.setCoverFile(storage.save(COVER_FOLDER, cover, FileStorage.IMAGE_TYPES));
        return CourseDto.from(course);
    }

    @Transactional(readOnly = true)
    public Course find(long id) {
        return courses.findById(id).orElseThrow(() -> ApiException.notFound("Cours introuvable."));
    }

    /** Un enseignant ne peut agir que sur SES cours. */
    @Transactional(readOnly = true)
    // [EXPLICATION] Sécurité : un enseignant ne peut modifier que SES cours (sinon 403).
    public Course findOwned(CurrentUser teacher, long id) {
        teacher.requireTeacher();
        Course course = find(id);
        if (!course.getTeacherId().equals(teacher.id())) {
            throw ApiException.forbidden("Ce cours appartient à un autre enseignant.");
        }
        return course;
    }

    private static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
