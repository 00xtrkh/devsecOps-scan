package ma.enset.taskslab.config;

import ma.enset.taskslab.model.LabUser;
import ma.enset.taskslab.model.Role;
import ma.enset.taskslab.repository.LabUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class LabAdminSeed {
    @Bean
    ApplicationRunner seedLabAdmin(
        LabUserRepository users,
        PasswordEncoder passwords,
        @Value("${lab.admin.password}") String password
    ) {
        return args -> {
            if (!users.existsByUsername("lab-admin")) {
                LabUser admin = new LabUser();
                admin.setUsername("lab-admin");
                admin.setPasswordHash(passwords.encode(password));
                admin.setRole(Role.ADMIN);
                users.save(admin);
            }
        };
    }
}
