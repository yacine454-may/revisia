package dev.revisia.course.seed;

import dev.revisia.common.error.ApiException;
import dev.revisia.course.service.PdfTextExtractor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// [EXPLICATION] TEST UNITAIRE : vérifie que les PDF de démo se relisent bien (avec les accents) et qu'un faux
// PDF est refusé.
class CourseSeedPdfTest {

    private final PdfTextExtractor extractor = new PdfTextExtractor();

    @Test
    void generatedDemoPdfsAreReadableWithAccents() {
        for (CourseSeeder.DemoCourse demo : CourseSeeder.COURSES) {
            PdfTextExtractor.Extraction e = extractor.extract(SimplePdfWriter.write(demo.title(), demo.paragraphs()));
            assertThat(e.text()).startsWith(demo.title());
            assertThat(e.pageCount()).isGreaterThanOrEqualTo(1);
        }
        assertThat(extractor.extract(SimplePdfWriter.write("Été", List.of("Thylakoïdes, œuvre, ça"))).text())
                .contains("Thylakoïdes", "ça");
    }

    @Test
    void rejectsGarbage() {
        assertThatThrownBy(() -> extractor.extract("pas un pdf".getBytes()))
                .isInstanceOf(ApiException.class);
    }
}
