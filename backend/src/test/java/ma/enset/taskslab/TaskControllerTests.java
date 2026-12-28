package ma.enset.taskslab;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ma.enset.taskslab.model.LabUser;
import ma.enset.taskslab.model.Role;
import ma.enset.taskslab.repository.LabUserRepository;
import ma.enset.taskslab.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class TaskControllerTests {
    private static final String TEST_PASSWORD = "9505703d1ec9909ad0e8f725a0aeaea1";
    private final HttpClient client = HttpClient.newHttpClient();

    @Autowired TaskRepository tasks;
    @Autowired LabUserRepository users;
    @Autowired PasswordEncoder passwords;
    @LocalServerPort int port;
    @Value("${lab.admin.password}") String adminPassword;

    @BeforeEach
    void reset() {
        tasks.deleteAll();
        users.deleteAll();
        LabUser admin = new LabUser();
        admin.setUsername("lab-admin");
        admin.setPasswordHash(passwords.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        users.save(admin);
    }

    private HttpResponse<String> request(String method, String path, String json, String username, String password)
        throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (username != null) {
            String token = Base64.getEncoder().encodeToString(
                (username + ":" + password).getBytes(StandardCharsets.UTF_8));
            builder.header("Authorization", "Basic " + token);
        }
        if (json != null) builder.header("Content-Type", "application/json");
        builder.method(method, json == null ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(json));
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> register(String username) throws Exception {
        return request("POST", "/api/auth/register",
            "{\"username\":\"" + username + "\",\"password\":\"" + TEST_PASSWORD + "\"}", null, null);
    }

    private HttpResponse<String> user(String method, String path, String body, String username) throws Exception {
        return request(method, path, body, username, TEST_PASSWORD);
    }

    private HttpResponse<String> admin(String method, String path, String body) throws Exception {
        return request(method, path, body, "lab-admin", adminPassword);
    }

    private long id(String json) {
        Matcher matcher = Pattern.compile("\"id\":(\\d+)").matcher(json);
        assertTrue(matcher.find(), "ID expected in response: " + json);
        return Long.parseLong(matcher.group(1));
    }

    private String task(String title) {
        return "{\"title\":\"" + title + "\",\"description\":\"Description locale\",\"status\":\"TODO\"}";
    }

    @Test
    void registrationCreatesAnOrdinaryUserAndLoginWorks() throws Exception {
        var created = register("alice");
        assertEquals(201, created.statusCode());
        assertTrue(created.body().contains("\"role\":\"USER\""));
        var me = user("GET", "/api/auth/me", null, "alice");
        assertEquals(200, me.statusCode());
        assertTrue(me.body().contains("\"username\":\"alice\""));
        assertFalse(me.body().contains("passwordHash"));
    }

    @Test
    void anonymousAndInvalidCredentialsCannotListTasks() throws Exception {
        assertEquals(401, request("GET", "/api/tasks", null, null, null).statusCode());
        register("alice");
        assertEquals(401, request("GET", "/api/tasks", null, "alice", "wrong").statusCode());
    }

    @Test
    void userCanCreateAndListOwnTasks() throws Exception {
        register("alice");
        assertEquals(201, user("POST", "/api/tasks", task("Réviser"), "alice").statusCode());
        var list = user("GET", "/api/tasks", null, "alice");
        assertEquals(200, list.statusCode());
        assertTrue(list.body().contains("\"title\":\"Réviser\""));
        assertTrue(list.body().contains("\"ownerUsername\":\"alice\""));
    }

    @Test
    void otherUserCannotReadEditOrDeletePrivateTask() throws Exception {
        register("alice");
        register("bob");
        long id = id(user("POST", "/api/tasks", task("Privée"), "alice").body());
        assertEquals(404, user("GET", "/api/tasks/" + id, null, "bob").statusCode());
        assertEquals(404, user("PUT", "/api/tasks/" + id, task("Volée"), "bob").statusCode());
        assertEquals(404, user("DELETE", "/api/tasks/" + id, null, "bob").statusCode());
        assertFalse(user("GET", "/api/tasks", null, "bob").body().contains("Privée"));
    }

    @Test
    void ownerCanUpdateAndDeleteTask() throws Exception {
        register("alice");
        long id = id(user("POST", "/api/tasks", task("Avant"), "alice").body());
        assertEquals(200, user("PUT", "/api/tasks/" + id, task("Après"), "alice").statusCode());
        assertTrue(user("GET", "/api/tasks/" + id, null, "alice").body().contains("Après"));
        assertEquals(204, user("DELETE", "/api/tasks/" + id, null, "alice").statusCode());
        assertEquals(404, user("GET", "/api/tasks/" + id, null, "alice").statusCode());
    }

    @Test
    void adminCanSeeAllTasksAndUsers() throws Exception {
        register("alice");
        register("bob");
        user("POST", "/api/tasks", task("Alice task"), "alice");
        user("POST", "/api/tasks", task("Bob task"), "bob");
        var list = admin("GET", "/api/tasks", null);
        assertEquals(200, list.statusCode());
        assertTrue(list.body().contains("Alice task"));
        assertTrue(list.body().contains("Bob task"));
        assertTrue(admin("GET", "/api/admin/users", null).body().contains("\"username\":\"bob\""));
    }

    @Test
    void ordinaryUserCannotManageRoles() throws Exception {
        register("alice");
        assertEquals(403, user("GET", "/api/admin/users", null, "alice").statusCode());
    }

    @Test
    void adminCanPromoteUser() throws Exception {
        long id = id(register("alice").body());
        assertEquals(200, admin("PUT", "/api/admin/users/" + id + "/role",
            "{\"role\":\"ADMIN\"}").statusCode());
        assertTrue(user("GET", "/api/auth/me", null, "alice").body().contains("\"role\":\"ADMIN\""));
        assertEquals(200, user("GET", "/api/admin/users", null, "alice").statusCode());
    }

    @Test
    void laboratorySearchRemainsUnscopedForBeforeScenario() throws Exception {
        register("alice");
        register("bob");
        user("POST", "/api/tasks", task("Exemple unique"), "alice");
        var found = user("GET", "/api/tasks/search?term=Exemple", null, "bob");
        assertEquals(200, found.statusCode());
        assertTrue(found.body().contains("\"ownerUsername\":\"alice\""));
    }

    @Test
    void taskInputStillHasNoValidationForLab() throws Exception {
        register("alice");
        assertEquals(201, user("POST", "/api/tasks", task(""), "alice").statusCode());
    }
}
