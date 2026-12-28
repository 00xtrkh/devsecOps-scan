package ma.enset.taskslab;

import ma.enset.taskslab.model.Task;
import ma.enset.taskslab.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;
import ma.enset.taskslab.controller.TaskController;
import ma.enset.taskslab.controller.LabController;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class TaskControllerTests {
    @Autowired TaskController controller;
    @Autowired LabController lab;
    @Autowired TaskRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private Task input(String title) {
        Task task = new Task();
        task.setTitle(title);
        task.setDescription("Description locale");
        task.setStatus("TODO");
        return task;
    }

    @Test
    void createStoresTask() {
        Task saved = controller.create(input("Première"));
        assertNotNull(saved.getId());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void listReturnsTasks() {
        controller.create(input("Première"));
        controller.create(input("Seconde"));
        assertEquals(2, controller.list().size());
    }

    @Test
    void readReturnsTask() {
        Task saved = controller.create(input("Lecture"));
        assertEquals("Lecture", controller.one(saved.getId()).getTitle());
    }

    @Test
    void updateModifiesTask() {
        Task saved = controller.create(input("Avant"));
        Task changed = controller.update(saved.getId(), input("Après"));
        assertEquals("Après", changed.getTitle());
        assertEquals("Après", controller.one(saved.getId()).getTitle());
    }

    @Test
    void deleteRemovesTask() {
        Task saved = controller.create(input("À supprimer"));
        controller.delete(saved.getId());
        assertTrue(controller.list().isEmpty());
    }

    @Test
    void missingTaskReturnsNotFound() {
        ResponseStatusException error =
            assertThrows(ResponseStatusException.class, () -> controller.one(-1L));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void searchReturnsMatchingTask() {
        controller.create(input("Réviser"));
        controller.create(input("Livrer"));
        assertEquals("Réviser", lab.search("Révis").get(0).getTitle());
    }
}
