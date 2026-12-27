package com.gym.service.provisioning;

import com.gym.domain.public_.entity.User;
import com.gym.enums.Role;
import com.gym.repository.public_.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class SuperAdminBootstrapRunnerTest {

    private static final String EMAIL = "root@gym.test";
    private static final String PASSWORD = "bootstrap-pass-for-tests";

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldCreateSuperAdminWhenNoneExists(CapturedOutput output) {
        when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded");

        run(configured());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals(EMAIL, saved.getValue().getEmail());
        assertEquals("encoded", saved.getValue().getPassword());
        assertEquals(Role.SUPERADMIN, saved.getValue().getRole());
        assertTrue(saved.getValue().getEnabled());
        assertTrue(!output.getAll().contains(PASSWORD));
    }

    @Test
    void shouldNotCreateWhenASuperAdminAlreadyExists() {
        when(userRepository.existsByRole(Role.SUPERADMIN)).thenReturn(true);

        run(configured());

        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "null, null",
            "root@gym.test, null",
            "null, some-password",
            "'', some-password",
            "root@gym.test, '   '"
    })
    void shouldNotCreateAndWarnWhenVariablesAreMissing(String email, String password, CapturedOutput output) {
        MockEnvironment environment = new MockEnvironment();
        if (email != null) {
            environment.setProperty("SUPERADMIN_EMAIL", email);
        }
        if (password != null) {
            environment.setProperty("SUPERADMIN_PASSWORD", password);
        }

        run(environment);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
        assertTrue(output.getAll().contains("set SUPERADMIN_EMAIL and SUPERADMIN_PASSWORD"));
    }

    @Test
    void shouldNotCreateWhenTheEmailBelongsToAnotherUser(CapturedOutput output) {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        run(configured());

        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
        assertTrue(!output.getAll().contains(PASSWORD));
    }

    private MockEnvironment configured() {
        return new MockEnvironment()
                .withProperty("SUPERADMIN_EMAIL", EMAIL)
                .withProperty("SUPERADMIN_PASSWORD", PASSWORD);
    }

    private void run(MockEnvironment environment) {
        new SuperAdminBootstrapRunner(userRepository, passwordEncoder, environment)
                .run(new DefaultApplicationArguments());
    }
}
