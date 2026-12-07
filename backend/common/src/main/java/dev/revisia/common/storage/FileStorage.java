package dev.revisia.common.storage;

import dev.revisia.common.error.ApiException;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Stockage local des fichiers déposés (PDF, images) : {@code <root>/<dossier>/<uuid>.<ext>}.
 * Seul le nom du fichier est enregistré en base.
 */
public class FileStorage {

    public static final Set<String> PDF_TYPES = Set.of("application/pdf");
    public static final Set<String> IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/gif", "image/webp");

    private static final Map<String, String> EXTENSIONS = Map.of(
            "application/pdf", "pdf",
            "image/png", "png",
            "image/jpeg", "jpg",
            "image/gif", "gif",
            "image/webp", "webp");

    /** Noms produits par save() : pas de "/" ni "..", ce qui empêche de sortir du dossier. */
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_-]+\\.[A-Za-z0-9]{1,5}");

    private final Path root;

    public FileStorage(Path root) {
        this.root = root.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.root);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible de créer " + this.root, e);
        }
    }

    /** Enregistre un fichier envoyé par l'utilisateur, après contrôle de son type. */
    public String save(String folder, MultipartFile file, Set<String> allowedTypes) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("Fichier vide.");
        String type = file.getContentType();
        if (type == null || !allowedTypes.contains(type)) {
            throw ApiException.badRequest("Type de fichier non accepté : " + type);
        }
        try {
            return save(folder, file.getBytes(), EXTENSIONS.getOrDefault(type, "bin"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Enregistre des octets ; renvoie le nom du fichier créé. */
    public String save(String folder, byte[] data, String extension) {
        String name = UUID.randomUUID() + "." + extension;
        try {
            Path dir = Files.createDirectories(root.resolve(folder));
            Files.write(dir.resolve(name), data);
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException("Échec de l'enregistrement de " + name, e);
        }
    }

    public Resource load(String folder, String file) {
        if (file == null || !SAFE_NAME.matcher(file).matches()) throw ApiException.notFound("Fichier introuvable.");
        Path path = root.resolve(folder).resolve(file).normalize();
        if (!path.startsWith(root) || !Files.isRegularFile(path)) throw ApiException.notFound("Fichier introuvable.");
        return new FileSystemResource(path);
    }

    /** Supprime un fichier (s'il existe). */
    public void delete(String folder, String file) {
        if (file == null || !SAFE_NAME.matcher(file).matches()) return;
        try {
            Files.deleteIfExists(root.resolve(folder).resolve(file).normalize());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public MediaType mediaType(String file) {
        return MediaTypeFactory.getMediaType(file).orElse(MediaType.APPLICATION_OCTET_STREAM);
    }
}
