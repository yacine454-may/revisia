package dev.revisia.course.service;

import dev.revisia.common.error.ApiException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Extrait le texte d'un PDF (PDFBox 3). Refuse les PDF illisibles ou sans texte (scannés). */
// [EXPLICATION] EXTRACTION DU TEXTE d'un PDF avec la bibliothèque PDFBox. Un PDF scanné (images seulement)
// est refusé.
@Component
public class PdfTextExtractor {

    /** Garde-fou de stockage ; ai-service tronque encore avant l'envoi au modèle. */
    static final int MAX_STORED_CHARS = 200_000;

    public record Extraction(String text, int pageCount) {
    }

    public Extraction extract(byte[] pdf) {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            // [EXPLICATION] PDFTextStripper lit tout le texte de toutes les pages.
            String text = new PDFTextStripper().getText(doc).strip();
            if (text.isBlank()) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Aucun texte trouvé dans le PDF (document scanné ?). Déposez un PDF contenant du texte.");
            }
            if (text.length() > MAX_STORED_CHARS) text = text.substring(0, MAX_STORED_CHARS);
            return new Extraction(text, doc.getNumberOfPages());
        } catch (IOException e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "PDF illisible, corrompu ou protégé par mot de passe.");
        }
    }
}
