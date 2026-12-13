package dev.revisia.course.seed;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/** Fabrique un PDF texte simple (titre + paragraphes, retour à la ligne automatique) pour les cours de démo. */
// [EXPLICATION] Fabrique un vrai fichier PDF (avec PDFBox) à partir d'un titre et de paragraphes. Sert
// seulement aux cours de démo.
final class SimplePdfWriter {

    private static final float MARGIN = 60;
    private static final float BODY_SIZE = 11;
    private static final float LEADING = 16;

    private SimplePdfWriter() {
    }

    static byte[] write(String title, List<String> paragraphs) {
        PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            float width = PDRectangle.A4.getWidth() - 2 * MARGIN;
            List<String> lines = new ArrayList<>();
            for (String p : paragraphs) {
                lines.addAll(wrap(p, regular, width));
                lines.add("");
            }

            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            PDPageContentStream cs = new PDPageContentStream(doc, page);
            float y = PDRectangle.A4.getHeight() - MARGIN;
            cs.beginText();
            cs.setFont(bold, 18);
            cs.newLineAtOffset(MARGIN, y);
            cs.showText(title);
            cs.setFont(regular, BODY_SIZE);
            cs.newLineAtOffset(0, -2 * LEADING);
            y -= 2 * LEADING;

            for (String line : lines) {
                if (y < MARGIN) { // nouvelle page
                    cs.endText();
                    cs.close();
                    page = new PDPage(PDRectangle.A4);
                    doc.addPage(page);
                    cs = new PDPageContentStream(doc, page);
                    y = PDRectangle.A4.getHeight() - MARGIN;
                    cs.beginText();
                    cs.setFont(regular, BODY_SIZE);
                    cs.newLineAtOffset(MARGIN, y);
                }
                cs.showText(line);
                cs.newLineAtOffset(0, -LEADING);
                y -= LEADING;
            }
            cs.endText();
            cs.close();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> wrap(String text, PDType1Font font, float width) throws IOException {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (font.getStringWidth(candidate) / 1000 * BODY_SIZE > width && !line.isEmpty()) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }
}
