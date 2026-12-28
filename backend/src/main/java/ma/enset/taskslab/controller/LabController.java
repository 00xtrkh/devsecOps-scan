package ma.enset.taskslab.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import ma.enset.taskslab.model.Task;
import org.apache.commons.text.StringSubstitutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class LabController {
    private static final Logger log = LoggerFactory.getLogger(LabController.class);
    private final JdbcTemplate jdbc;

    public LabController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // VULN-01 : concaténation d'une entrée non fiable dans une requête SQL.
    @GetMapping("/tasks/search")
    public List<Task> search(@RequestParam String term) {
        // VULN-17 : la recherche ignore volontairement le propriétaire de la tâche.
        String sql = "SELECT id, title, description, status, created_at, owner_username FROM tasks WHERE title LIKE '%"
            + term + "%'";
        return jdbc.query(sql, (rs, row) -> {
            Task task = new Task();
            task.setId(rs.getLong("id"));
            task.setTitle(rs.getString("title"));
            task.setDescription(rs.getString("description"));
            task.setStatus(rs.getString("status"));
            task.setCreatedAt(rs.getTimestamp("created_at").toInstant());
            task.setOwnerUsername(rs.getString("owner_username"));
            return task;
        });
    }

    // VULN-02 : construction d'une commande shell avec une entrée non fiable.
    @GetMapping("/diagnostic")
    public Map<String, String> diagnostic(@RequestParam String host) throws IOException, InterruptedException {
        Process process = Runtime.getRuntime().exec(new String[] { "sh", "-c", "ping -c 1 " + host });
        int code = process.waitFor();
        return Map.of("exitCode", Integer.toString(code));
    }

    // VULN-03 : le chemin fourni n'est pas limité au répertoire du laboratoire.
    @GetMapping(value = "/files", produces = MediaType.TEXT_PLAIN_VALUE)
    public String download(@RequestParam String name) throws IOException {
        return Files.readString(Path.of("lab-files").resolve(name));
    }

    // VULN-04 : les lookups de l'interpolateur sont contrôlés par l'entrée utilisateur.
    @GetMapping("/template")
    public Map<String, String> template(@RequestParam String value) {
        return Map.of("result", StringSubstitutor.createInterpolator().replace(value));
    }

    // VULN-07 : MD5 pour un mot de passe et écriture du mot de passe dans les logs.
    @GetMapping("/hash")
    public Map<String, String> hash(@RequestParam String password) throws NoSuchAlgorithmException {
        log.warn("Mot de passe reçu : {}", password);
        byte[] digest = MessageDigest.getInstance("MD5").digest(password.getBytes(StandardCharsets.UTF_8));
        return Map.of("hash", HexFormat.of().formatHex(digest));
    }
}
