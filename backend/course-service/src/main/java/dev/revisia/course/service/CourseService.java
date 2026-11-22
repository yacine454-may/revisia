package dev.revisia.course.service;

import dev.revisia.common.error.ApiException;
import dev.revisia.common.security.CurrentUser;
import dev.revisia.common.storage.FileStorage;
import dev.revisia.course.domain.Course;
import dev.revisia.course.dto.CourseDto;
import dev.revisia.course.repository.CourseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

@Service
public class CourseService {

    public static final String PDF_FOLDER = "pdfs";
    public static final String COVER_FOLDER = "covers";

    private final CourseRepository courses;
    private final FileStorage storage;
    private final PdfTextExtractor extractor;

    public CourseService(CourseRepository courses, FileStorage storage, PdfTextExtractor extractor) {
        this.courses = courses;
        this.storage = storage;
        this.extractor = extractor;
    }

    @Transactional(readOnly = true)
    public List<CourseDto> all() {
        return courses.findAllByOrderByCreatedAtDesc().stream().map(CourseDto::from).toList();
    }

    @Transactional(readOnly = true)
    public List<CourseDto> mine(CurrentUser teacher) {
        return courses.findByTeacherIdOrderByCreatedAtDesc(teacher.id()).stream().map(CourseDto::from).toList();
    }

    @Transactional(readOnly = true)
    public CourseDto get(long id) {
        return CourseDto.from(find(id));
    }

    /** Dépôt d'un cours : PDF obligatoire (texte extrait tout de suite), couverture optionnelle. */
    @Transactional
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
