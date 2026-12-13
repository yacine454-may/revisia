package dev.revisia.quiz.seed;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Mise à niveau d'une base créée par une version précédente : la colonne "type" était un ENUM H2 limité à
 * SINGLE_CHOICE, qui refuserait TRUE_FALSE et MULTIPLE_CHOICE. On la passe en texte (sans effet si c'est déjà fait).
 */
// [EXPLICATION] Petite mise à jour d'une ancienne base au démarrage (colonne type passée en texte). Sans
// effet sinon.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SchemaUpgrade implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    public SchemaUpgrade(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbc.execute("ALTER TABLE questions ALTER COLUMN type SET DATA TYPE VARCHAR(24)");
    }
}
