package dev.revisia.course.web;

import dev.revisia.common.security.CurrentUser;
import dev.revisia.common.storage.FileStorage;
import dev.revisia.course.domain.Course;
import dev.revisia.course.dto.CourseDto;
import dev.revisia.course.service.CourseService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;

/** REST : le dépôt de fichiers (multipart) est le cas d'usage typique de REST. */
// [EXPLICATION] CONTRÔLEUR REST des cours : /api/courses/... (JWT obligatoire, sauf les images de
// couverture).
@RestController
public class CourseController {

    private final CourseService courseService;
    private final FileStorage storage;

    public CourseController(CourseService courseService, FileStorage storage) {
        this.courseService = courseService;
        this.storage = storage;
    }

    // [EXPLICATION] GET /api/courses : tous les cours.
    @GetMapping("/api/courses")
    public List<CourseDto> all(CurrentUser user) {
        return courseService.all();
    }

    // [EXPLICATION] GET /api/courses/mine : les cours de l'enseignant connecté (page « Mes cours »).
    @GetMapping("/api/courses/mine")
    public List<CourseDto> mine(CurrentUser user) {
        return courseService.mine(user.requireTeacher());
    }

    @GetMapping("/api/courses/{id}")
    public CourseDto get(CurrentUser user, @PathVariable long id) {
        return courseService.get(id);
    }

    // [EXPLICATION] POST /api/courses : dépôt d'un cours. Envoi « multipart » = formulaire avec fichiers (le
    // PDF et la couverture).
    @PostMapping(value = "/api/courses", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CourseDto create(CurrentUser user,
                            @RequestParam String title,
                            @RequestParam(required = false) String description,
                            @RequestPart("pdf") MultipartFile pdf,
                            @RequestPart(value = "cover", required = false) MultipartFile cover) {
        return courseService.create(user, title, description, pdf, cover);
    }

    public record CourseUpdate(String title, String description) {
    }

    /** Modifier le titre et la description. */
    @PutMapping("/api/courses/{id}")
    public CourseDto update(CurrentUser user, @PathVariable long id, @RequestBody CourseUpdate body) {
        return courseService.update(user, id, body.title(), body.description());
    }

    /** Supprimer un cours (refusé s'il a des quiz). */
    @DeleteMapping("/api/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(CurrentUser user, @PathVariable long id) {
        courseService.delete(user, id);
    }

    @PutMapping(value = "/api/courses/{id}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CourseDto updateCover(CurrentUser user, @PathVariable long id, @RequestPart("file") MultipartFile file) {
        return courseService.updateCover(user, id, file);
    }

    /** Le PDF original, affiché dans le navigateur (aperçu du cours). */
    // [EXPLICATION] GET /api/courses/{id}/pdf : renvoie le PDF pour l'afficher dans le navigateur.
    @GetMapping("/api/courses/{id}/pdf")
    public ResponseEntity<Resource> pdf(CurrentUser user, @PathVariable long id) {
        Course course = courseService.find(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(course.getTitle() + ".pdf").build().toString())
                .body(storage.load(CourseService.PDF_FOLDER, course.getPdfFile()));
    }

    /** Multimédia : images de couverture (public, pour les balises img). */
    // [EXPLICATION] GET /api/media/covers/xxx.png : image de couverture (publique, pour les balises <img>).
    @GetMapping("/api/media/covers/{file}")
    public ResponseEntity<Resource> cover(@PathVariable String file) {
        return ResponseEntity.ok()
                .contentType(storage.mediaType(file))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)))
                .body(storage.load(CourseService.COVER_FOLDER, file));
    }
}
