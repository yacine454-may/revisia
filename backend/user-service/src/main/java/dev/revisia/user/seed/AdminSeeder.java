package dev.revisia.user.seed;

import dev.revisia.user.domain.AppUser;
import dev.revisia.user.domain.Role;
import dev.revisia.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crée le compte administrateur à chaque démarrage s'il n'existe pas encore
 * (identifiants dans config-repo/user-service.yml : revisia.admin.email / password).
 */
// [EXPLICATION] SEED = données créées au DÉMARRAGE (ApplicationRunner.run s'exécute une fois quand le service
// démarre).
// Celui-ci crée le compte administrateur s'il n'existe pas encore.
@Component
@Order(10) // après SchemaUpgrade
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public AdminSeeder(UserRepository users, PasswordEncoder passwordEncoder,
                       @Value("${revisia.admin.email}") String email, @Value("${revisia.admin.password}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email.strip().toLowerCase();
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByEmailIgnoreCase(email)) return;
        users.save(new AppUser(email, passwordEncoder.encode(password), "Administrateur", Role.ADMIN));
        log.info("Compte administrateur créé : {}", email);
    }
}
