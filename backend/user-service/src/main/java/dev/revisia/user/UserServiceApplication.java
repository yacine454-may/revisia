package dev.revisia.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * [BACKEND - service métier] user-service : comptes enseignant / étudiant, connexion (JWT), avatars.
 * Base : userdb. Exposé via la gateway : /api/auth/**, /api/users/**, /api/media/avatars/**.
 */
@SpringBootApplication
public class UserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
