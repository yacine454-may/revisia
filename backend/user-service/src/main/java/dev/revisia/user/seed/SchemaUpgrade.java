package dev.revisia.user.seed;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Mise à niveau d'une base créée par une version précédente : la colonne "role" était un ENUM H2 limité à
 * TEACHER/STUDENT, qui refuserait ADMIN. On la passe en texte. L'instruction est sans effet si c'est déjà fait.
 * (Hibernate, en mode ddl-auto=update, ajoute des colonnes mais ne change jamais le type d'une colonne existante.)
 */
// [EXPLICATION] Petite mise à jour de la base au démarrage : la colonne role passe en texte pour accepter
// ADMIN.
// Utile seulement pour une ancienne base ; sans effet sinon.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SchemaUpgrade implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    public SchemaUpgrade(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("ALTER TABLE users ALTER COLUMN role SET DATA TYPE VARCHAR(16)");
    }
}
