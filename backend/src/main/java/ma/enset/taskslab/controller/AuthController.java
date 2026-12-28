package ma.enset.taskslab.controller;

import java.security.Principal;
import java.util.List;

import ma.enset.taskslab.config.JwtService;
import ma.enset.taskslab.model.LabUser;
import ma.enset.taskslab.model.Role;
import ma.enset.taskslab.repository.LabUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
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
@RequestMapping("/api")
public class AuthController {
    private final LabUserRepository users;
    private final PasswordEncoder passwords;
    private final JwtService jwt;

    public AuthController(LabUserRepository users, PasswordEncoder passwords, JwtService jwt) {
        this.users = users;
        this.passwords = passwords;
        this.jwt = jwt;
    }

    public record Registration(String username, String password) {}
    public record Login(String username, String password) {}
    public record LoginResponse(String token, AccountView account) {}
    public record RoleChange(Role role) {}
    public record AccountView(Long id, String username, Role role) {
        static AccountView from(LabUser account) {
            return new AccountView(account.getId(), account.getUsername(), account.getRole());
        }
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountView register(@RequestBody Registration input) {
        if (input.username() == null || !input.username().matches("[a-zA-Z0-9_-]{3,32}")
            || input.password() == null || input.password().length() < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid account details");
        }
        if (users.existsByUsername(input.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account already exists");
        }
        LabUser account = new LabUser();
        account.setUsername(input.username());
        account.setPasswordHash(passwords.encode(input.password()));
        account.setRole(Role.USER);
        return AccountView.from(users.save(account));
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@RequestBody Login input) {
        if (input.username() == null || input.password() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        LabUser account = users.findByUsername(input.username())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        if (!passwords.matches(input.password(), account.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        return new LoginResponse(jwt.issue(account.getUsername()), AccountView.from(account));
    }

    @GetMapping("/auth/me")
    public AccountView me(Principal principal) {
        return AccountView.from(users.findByUsername(principal.getName()).orElseThrow());
    }

    @GetMapping("/admin/users")
    public List<AccountView> users() {
        return users.findAll().stream().map(AccountView::from).toList();
    }

    @PutMapping("/admin/users/{id}/role")
    public AccountView changeRole(@PathVariable Long id, @RequestBody RoleChange input) {
        if (input.role() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role required");
        }
        LabUser account = users.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        account.setRole(input.role());
        return AccountView.from(users.save(account));
    }
}
