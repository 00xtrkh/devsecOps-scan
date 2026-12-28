package ma.enset.taskslab.repository;

import java.util.Optional;

import ma.enset.taskslab.model.LabUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LabUserRepository extends JpaRepository<LabUser, Long> {
    Optional<LabUser> findByUsername(String username);
    boolean existsByUsername(String username);
}
