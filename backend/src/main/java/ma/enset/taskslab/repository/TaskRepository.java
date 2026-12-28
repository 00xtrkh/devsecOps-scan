package ma.enset.taskslab.repository;

import java.util.List;

import ma.enset.taskslab.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByOwnerUsernameOrderByIdDesc(String ownerUsername);
}
