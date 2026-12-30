package com.gym.service.impl;

import com.gym.domain.public_.entity.User;
import com.gym.dto.request.CreateUserRequest;
import com.gym.enums.Role;
import com.gym.exception.ConflictException;
import com.gym.repository.public_.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuperAdminServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @InjectMocks
    private SuperAdminServiceImpl service;

    private final CreateUserRequest request = new CreateUserRequest("ana@gym.test", "secret-123", "Ana");

    @Test
    void shouldCreateAnEnabledAdminWithAnEncodedPassword() {
        when(passwordEncoder.encode("secret-123")).thenReturn("hash");

        service.createAdmin(request);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals(Role.ADMIN, saved.getValue().getRole());
        assertEquals("hash", saved.getValue().getPassword());
        assertEquals(true, saved.getValue().getEnabled());
    }

    @Test
    void shouldRejectADuplicatedEmail() {
        when(userRepository.existsByEmail("ana@gym.test")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.createAdmin(request));

        verify(userRepository, never()).save(any());
    }
}
