package ma.enset.taskslab.controller;

import java.util.List;

import ma.enset.taskslab.model.Task;
import ma.enset.taskslab.repository.LabUserRepository;
import ma.enset.taskslab.repository.TaskRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class AdminTaskController {
    private final TaskRepository tasks;
    private final LabUserRepository users;

    public AdminTaskController(TaskRepository tasks, LabUserRepository users) {
        this.tasks = tasks;
        this.users = users;
    }

    public record Assignment(String username) {}
    public record Overview(long users, long tasks, long todo, long inProgress, long done) {}

    @GetMapping("/overview")
    public Overview overview() {
        List<Task> all = tasks.findAll();
        return new Overview(users.count(), all.size(),
            count(all, "TODO"), count(all, "IN_PROGRESS"), count(all, "DONE"));
    }

    private long count(List<Task> tasks, String status) {
        return tasks.stream().filter(task -> status.equals(task.getStatus())).count();
    }

    // VULN-05 reste présent : aucun contrôle sur le titre, la description ou le statut.
    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public Task createForUser(@RequestBody Task task) {
        requireUser(task.getOwnerUsername());
        task.setId(null);
        return tasks.save(task);
    }

    @PutMapping("/tasks/{id}/assign")
    public Task assign(@PathVariable Long id, @RequestBody Assignment input) {
        requireUser(input.username());
        Task task = tasks.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
        task.setOwnerUsername(input.username());
        return tasks.save(task);
    }

    private void requireUser(String username) {
        if (username == null || !users.existsByUsername(username)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown assignee");
        }
    }
}
