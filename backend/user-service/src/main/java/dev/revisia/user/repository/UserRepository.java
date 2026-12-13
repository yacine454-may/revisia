package dev.revisia.user.repository;

import dev.revisia.user.domain.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

// [EXPLICATION] REPOSITORY = accès à la base de données. On écrit seulement le NOM des méthodes :
// Spring Data JPA écrit le SQL tout seul. JpaRepository donne déjà save, findById, findAll, delete...
public interface UserRepository extends JpaRepository<AppUser, Long> {

    // [EXPLICATION] → SELECT * FROM users WHERE LOWER(email) = LOWER(?)  (utilisé à la connexion)
    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /** Page d'administration : les demandes en attente d'abord, puis les plus récents. */
    List<AppUser> findAllByOrderByApprovedAscCreatedAtDesc();
}
