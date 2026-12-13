package dev.revisia.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * [BACKEND - service métier] user-service : comptes enseignant / étudiant, connexion (JWT), avatars.
 * Base : userdb. Exposé via la gateway : /api/auth/**, /api/users/**, /api/media/avatars/**.
 */
// [EXPLICATION] USER-SERVICE (port 8081, base userdb) : les COMPTES. Inscription, connexion (création du
// JWT),
// profil, avatar, administration des comptes.
// CLASSE DE DÉMARRAGE du service : main() lance Spring Boot.
// Spring scanne ensuite les dossiers voisins et crée les objets : web/ (contrôleurs REST = les URL),
// service/ (la logique), repository/ (accès à la base), domain/ (les tables), dto/ (les données JSON), seed/
// (données de démo).
@SpringBootApplication
public class UserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
