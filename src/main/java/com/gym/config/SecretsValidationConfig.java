package com.gym.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Stops the application before the datasource, Flyway or JWT beans are created when a
 * required secret is missing or insecure. Error messages never include the values.
 */
@Configuration(proxyBeanMethods = false)
public class SecretsValidationConfig {

    static final int MIN_JWT_SECRET_BYTES = 64;

    /** SHA-256 of the signing key that was committed to Git and must never be used again. */
    private static final String LEAKED_JWT_SECRET_SHA256 =
            "e4fd147c0d8ec6b0f393e8cc443b7ff524f966c7be78e3ca5183073e1debae91";

    private static final List<String> EXAMPLE_JWT_MARKERS =
            List.of("your-", "your_", "changeme", "change-me", "change_me", "example", "placeholder", "my-test");

    private static final Set<String> TRIVIAL_DB_PASSWORDS = Set.of(
            "postgres", "postgresql", "admin", "root", "password", "secret", "changeme",
            "1234", "123456", "12345678");

    @Bean
    static BeanFactoryPostProcessor secretsValidator(Environment environment) {
        return beanFactory -> validate(environment);
    }

    private static void validate(Environment environment) {
        List<String> errors = new ArrayList<>();

        required(environment, "spring.datasource.url", "DB_URL", errors);
        String username = required(environment, "spring.datasource.username", "DB_USERNAME", errors);
        String password = required(environment, "spring.datasource.password", "DB_PASSWORD", errors);
        String jwtSecret = required(environment, "jwt.secret", "JWT_SECRET", errors);

        if (password != null && (TRIVIAL_DB_PASSWORDS.contains(password.toLowerCase(Locale.ROOT))
                || password.equalsIgnoreCase(username))) {
            errors.add("DB_PASSWORD is a trivial password or equals the username");
        }

        if (jwtSecret != null) {
            String lowerCase = jwtSecret.toLowerCase(Locale.ROOT);
            if (jwtSecret.getBytes(StandardCharsets.UTF_8).length < MIN_JWT_SECRET_BYTES) {
                errors.add("JWT_SECRET must be at least " + MIN_JWT_SECRET_BYTES + " bytes long");
            }
            if (EXAMPLE_JWT_MARKERS.stream().anyMatch(lowerCase::contains)) {
                errors.add("JWT_SECRET looks like an example value");
            }
            if (LEAKED_JWT_SECRET_SHA256.equals(sha256(jwtSecret))) {
                errors.add("JWT_SECRET is the key that was committed to Git; generate a new one");
            }
        }

        if (!errors.isEmpty()) {
            throw new IllegalStateException("Invalid security configuration: " + String.join("; ", errors));
        }
    }

    private static String required(Environment environment, String property, String variable, List<String> errors) {
        String value;
        try {
            value = environment.getProperty(property);
        } catch (IllegalArgumentException unresolvedPlaceholder) {
            value = null;
        }
        if (value == null || value.isBlank() || value.startsWith("${")) {
            errors.add(variable + " is required (property " + property + ")");
            return null;
        }
        return value;
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
