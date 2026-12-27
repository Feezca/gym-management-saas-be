package com.gym.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SecretsValidationConfigTest {

    private static final String STRONG_SECRET = "k7Qp2Lx9".repeat(8);

    @Test
    void startsWhenAllVariablesAreValid() {
        run(validVariables()).run(context -> assertThat(context).hasNotFailed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"DB_URL", "DB_USERNAME", "DB_PASSWORD", "JWT_SECRET"})
    void failsWhenARequiredVariableIsMissing(String variable) {
        Map<String, Object> variables = validVariables();
        variables.remove(variable);

        assertFailure(variables, variable + " is required");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "DB_PASSWORD|''",
            "DB_PASSWORD|'   '",
            "JWT_SECRET|''",
            "JWT_SECRET|${UNDEFINED_VARIABLE}"
    })
    void failsWhenAVariableIsBlankOrUnresolved(String variable, String value) {
        Map<String, Object> variables = validVariables();
        variables.put(variable, value);

        assertFailure(variables, variable + " is required");
    }

    @Test
    void failsWithAShortJwtSecretWithoutPrintingIt() {
        Map<String, Object> variables = validVariables();
        variables.put("JWT_SECRET", "short-Zq81");

        run(variables).run(context -> assertThat(context.getStartupFailure())
                .hasMessageContaining("JWT_SECRET must be at least 64 bytes")
                .hasMessageNotContaining("short-Zq81"));
    }

    @Test
    void failsWithAnExampleJwtSecret() {
        Map<String, Object> variables = validVariables();
        variables.put("JWT_SECRET", "your-super-secret-key-".repeat(4));

        assertFailure(variables, "JWT_SECRET looks like an example value");
    }

    @ParameterizedTest
    @ValueSource(strings = {"postgres", "Admin", "changeme", "gym_app"})
    void failsWithATrivialDatabasePassword(String password) {
        Map<String, Object> variables = validVariables();
        variables.put("DB_PASSWORD", password);

        assertFailure(variables, "DB_PASSWORD is a trivial password");
    }

    @Test
    void applicationYmlHasNoHardcodedCredentials() throws IOException {
        var yml = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml")).get(0);

        assertThat(yml.getProperty("spring.datasource.url")).hasToString("${DB_URL}");
        assertThat(yml.getProperty("spring.datasource.username")).hasToString("${DB_USERNAME}");
        assertThat(yml.getProperty("spring.datasource.password")).hasToString("${DB_PASSWORD}");
        assertThat(yml.getProperty("jwt.secret")).hasToString("${JWT_SECRET}");
    }

    private static Map<String, Object> validVariables() {
        Map<String, Object> variables = new HashMap<>();
        variables.put("DB_URL", "jdbc:postgresql://localhost:5433/gym_db");
        variables.put("DB_USERNAME", "gym_app");
        variables.put("DB_PASSWORD", "a-Strong-db-Pass-42");
        variables.put("JWT_SECRET", STRONG_SECRET);
        return variables;
    }

    /** Uses the real application.yml, isolated from the variables of the machine running the tests. */
    private static ApplicationContextRunner run(Map<String, Object> variables) {
        return new ApplicationContextRunner()
                .withInitializer(context -> {
                    var sources = context.getEnvironment().getPropertySources();
                    sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
                    sources.replace(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                            new SystemEnvironmentPropertySource(
                                    StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, variables));
                    try {
                        new YamlPropertySourceLoader()
                                .load("application", new ClassPathResource("application.yml"))
                                .forEach(sources::addLast);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                })
                .withUserConfiguration(SecretsValidationConfig.class);
    }

    private static void assertFailure(Map<String, Object> variables, String message) {
        run(variables).run(context -> assertThat(context.getStartupFailure()).hasMessageContaining(message));
    }
}
