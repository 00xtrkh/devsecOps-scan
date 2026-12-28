package ma.enset.taskslab.controller;

import java.security.Principal;
import java.util.List;

import ma.enset.taskslab.model.Task;
import ma.enset.taskslab.repository.TaskRepository;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/tasks")
@CrossOrigin(origins = "*") // VULN-06 : CORS permissif.
public class TaskController {
    private final TaskRepository tasks;

    public TaskController(TaskRepository tasks) {
        this.tasks = tasks;
    }

    @GetMapping
    public List<Task> list(Authentication authentication) {
        if (isAdmin(authentication)) {
            return tasks.findAll();
        }
        return tasks.findByOwnerUsernameOrderByIdDesc(authentication.getName());
    }

    @GetMapping("/{id}")
    public Task one(@PathVariable Long id, Authentication authentication) {
        Task task = tasks.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
        if (!isAdmin(authentication) && !authentication.getName().equals(task.getOwnerUsername())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found");
        }
        return task;
    }

    // VULN-05 : aucune validation du corps ni de la taille des champs.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Task create(@RequestBody Task task, Principal principal) {
        task.setId(null);
        task.setOwnerUsername(principal.getName());
        return tasks.save(task);
    }

    // VULN-05 : aucune validation des entrées lors de la modification.
    @PutMapping("/{id}")
    public Task update(@PathVariable Long id, @RequestBody Task input, Authentication authentication) {
        Task task = one(id, authentication);
        task.setTitle(input.getTitle());
        task.setDescription(input.getDescription());
        task.setStatus(input.getStatus());
        return tasks.save(task);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        tasks.delete(one(id, authentication));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
            .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
