package com.gym.service.provisioning;

import com.gym.domain.public_.entity.User;
import com.gym.enums.Role;
import com.gym.repository.public_.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first SUPERADMIN at startup from environment variables. It does nothing once
 * a SUPERADMIN exists. The password is never logged.
 */
@Component
@Slf4j
public class SuperAdminBootstrapRunner implements ApplicationRunner {

    static final String EMAIL_VARIABLE = "SUPERADMIN_EMAIL";
    static final String PASSWORD_VARIABLE = "SUPERADMIN_PASSWORD";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public SuperAdminBootstrapRunner(UserRepository userRepository,
                                     PasswordEncoder passwordEncoder,
                                     Environment environment) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.SUPERADMIN)) {
            return;
        }

        String email = environment.getProperty(EMAIL_VARIABLE);
        String password = environment.getProperty(PASSWORD_VARIABLE);
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            log.warn("No SUPERADMIN exists and none was created: set {} and {} and restart",
                    EMAIL_VARIABLE, PASSWORD_VARIABLE);
            return;
        }

        // Never promote or overwrite an existing account.
        if (userRepository.existsByEmail(email)) {
            log.warn("No SUPERADMIN was created: the email in {} already belongs to another user",
                    EMAIL_VARIABLE);
            return;
        }

        User admin = new User();
        admin.setName("Super Admin");
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRole(Role.SUPERADMIN);
        admin.setEnabled(true);
        userRepository.save(admin);
        log.info("First SUPERADMIN user created");
    }
}
