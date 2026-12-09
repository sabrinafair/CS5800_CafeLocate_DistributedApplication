package edu.cpp.cafelocate.application.infrastructure.persistence;

import edu.cpp.cafelocate.application.domain.account.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Canonical lowercase identifiers are stored; database uniqueness is enforced on both columns. */
public interface UserRepository extends JpaRepository<User, UUID> {
    boolean existsByEmail(String email);
    boolean existsByUsername(String username);
    Optional<User> findByEmail(String email);
    Optional<User> findByUsername(String username);
}
