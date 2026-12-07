package dev.revisia.user.repository;

import dev.revisia.user.domain.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /** Page d'administration : les demandes en attente d'abord, puis les plus récents. */
    List<AppUser> findAllByOrderByApprovedAscCreatedAtDesc();
}
