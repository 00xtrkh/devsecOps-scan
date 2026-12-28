package ma.enset.taskslab;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import ma.enset.taskslab.model.Task;
import ma.enset.taskslab.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;
import ma.enset.taskslab.controller.TaskController;
import ma.enset.taskslab.controller.LabController;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class TaskControllerTests {
    @Autowired TaskController controller;
    @Autowired LabController lab;
    @Autowired TaskRepository repository;
    @LocalServerPort int port;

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

    @Test
    void httpCrudIsReachableOnLoopback() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        URI uri = URI.create("http://127.0.0.1:" + port + "/api/tasks");
        HttpRequest create = HttpRequest.newBuilder(uri)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(
                "{\"title\":\"HTTP\",\"description\":\"Démo\",\"status\":\"TODO\"}"))
            .build();
        assertEquals(201, client.send(create, HttpResponse.BodyHandlers.ofString()).statusCode());
        HttpRequest list = HttpRequest.newBuilder(uri).GET().build();
        HttpResponse<String> response = client.send(list, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"title\":\"HTTP\""));
    }
}
