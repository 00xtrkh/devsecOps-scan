package ma.enset.taskslab.repository;

import ma.enset.taskslab.model.Task;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, Long> {
}
