package dev.revisia.user.seed;

import dev.revisia.common.storage.FileStorage;
import dev.revisia.common.storage.PlaceholderImages;
import dev.revisia.user.domain.AppUser;
import dev.revisia.user.domain.Role;
import dev.revisia.user.repository.UserRepository;
import dev.revisia.user.service.UserService;
import net.datafaker.Faker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Random;

/**
 * Données de test (une seule fois, si la base est vide) : 3 enseignants puis 40 étudiants.
 * Les ids sont donc stables : enseignants 1..3, étudiants 4..43 (utilisés par les seeds des autres services).
 * Mot de passe de tous les comptes de démo : {@value #DEMO_PASSWORD}. Étudiant de démo : etudiant@revisia.dev.
 */
// [EXPLICATION] Données de DÉMO, créées une seule fois si la base est vide : 3 enseignants
// (prof1..3@revisia.dev)
// et 40 étudiants (dont etudiant@revisia.dev). Mot de passe de tous : revisia123.
@Component
@Order(5) // avant AdminSeeder : les comptes de démo gardent les ids 1 à 43
public class UserSeeder implements ApplicationRunner {

    public static final String DEMO_PASSWORD = "revisia123";
    static final int TEACHERS = 3;
    static final int STUDENTS = 40;

    private static final Logger log = LoggerFactory.getLogger(UserSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final FileStorage storage;

    public UserSeeder(UserRepository users, PasswordEncoder passwordEncoder, FileStorage storage) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.storage = storage;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // [EXPLICATION] La base n'est pas vide : on ne refait rien.
        if (users.count() > 0) return;

        // [EXPLICATION] Faker invente des noms français ; la graine 42 donne les mêmes noms à chaque fois.
        Faker faker = new Faker(Locale.FRENCH, new Random(42)); // graine fixe : mêmes données à chaque fois
        String hash = passwordEncoder.encode(DEMO_PASSWORD);    // hashé une fois (BCrypt est lent exprès)

        for (int i = 1; i <= TEACHERS; i++) {
            create("prof" + i + "@revisia.dev", hash, "Prof. " + faker.name().lastName(), Role.TEACHER);
        }
        for (int i = 1; i <= STUDENTS; i++) {
            String first = faker.name().firstName();
            String last = faker.name().lastName();
            // Le 1er étudiant a une adresse fixe, facile à retenir pour la démo.
            String email = i == 1 ? "etudiant@revisia.dev"
                    : "%s.%s%02d@etu.revisia.dev".formatted(slug(first), slug(last), i);
            create(email, hash, first + " " + last, Role.STUDENT);
        }
        log.info("Données de test : {} enseignants (prof1..{}@revisia.dev) et {} étudiants créés, mot de passe '{}'",
                TEACHERS, TEACHERS, STUDENTS, DEMO_PASSWORD);
    }

    // [EXPLICATION] Crée un compte et son avatar (image avec les initiales).
    private void create(String email, String hash, String name, Role role) {
        AppUser user = users.save(new AppUser(email, hash, name, role));
        String initials = initials(name);
        user.setAvatarFile(storage.save(UserService.AVATAR_FOLDER,
                PlaceholderImages.png(128, 128, initials, user.getId().intValue()), "png"));
    }

    private static String initials(String name) {
        StringBuilder sb = new StringBuilder();
        for (String part : name.replace("Prof. ", "").split("\\s+")) {
            if (!part.isEmpty() && sb.length() < 2) sb.append(Character.toUpperCase(part.charAt(0)));
        }
        return sb.toString();
    }

    private static String slug(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z]", "")
                .toLowerCase(Locale.ROOT);
    }
}
