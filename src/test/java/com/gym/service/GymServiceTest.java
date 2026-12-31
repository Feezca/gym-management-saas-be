package com.gym.service;

import com.gym.domain.public_.entity.Gym;
import com.gym.domain.public_.entity.User;
import com.gym.dto.request.CreateGymRequest;
import com.gym.dto.response.CreateGymResponse;
import com.gym.enums.Role;
import com.gym.exception.BadRequestException;
import com.gym.exception.ResourceNotFoundException;
import com.gym.exception.ConflictException;
import com.gym.repository.public_.GymRepository;
import com.gym.repository.public_.UserRepository;
import com.gym.service.gym.impl.GymServiceImpl;
import com.gym.service.provisioning.TenantProvisioningService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GymServiceTest {

    @Mock
    private GymRepository gymRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TenantProvisioningService tenantProvisioningService;

    @InjectMocks
    private GymServiceImpl gymService;

    @Test
    void shouldCreateGymAndAssignTenantToAdmin() {

        // Arrange
        CreateGymRequest request = new CreateGymRequest();
        request.setName("WOD Gym");
        request.setAdminUserId(1L);

        User admin = new User();
        admin.setId(1L);
        admin.setEmail("admin@gym.com");
        admin.setRole(Role.ADMIN);

        when(userRepository.findForUpdateById(1L))
                .thenReturn(Optional.of(admin));

        when(gymRepository.save(any(Gym.class)))
                .thenAnswer(invocation -> {
                    Gym gym = invocation.getArgument(0);
                    gym.setId(10L);
                    gym.setCreatedAt(LocalDateTime.now());
                    return gym;
                });

        // Act
        CreateGymResponse response = gymService.createGym(request);

        // Assert
        assertNotNull(response);
        assertEquals(10L, response.getId());
        assertEquals("WOD Gym", response.getName());
        assertEquals(1L, response.getAdminUserId());

        assertEquals(10L, admin.getGym().getId());

        // El esquema se crea al final: si Flyway falla, el rollback deshace gym y usuario
        InOrder order = inOrder(gymRepository, userRepository, tenantProvisioningService);
        order.verify(gymRepository).save(any(Gym.class));
        order.verify(userRepository).save(admin);
        order.verify(gymRepository).flush();
        order.verify(tenantProvisioningService).createTenant(admin.getTenant());
    }

    @Test
    void shouldCreateAnotherGymWithoutReplacingTheCurrentAssignment() {

        User admin = new User();
        admin.setId(1L);
        admin.setRole(Role.ADMIN);
        admin.setTenant("gym_existing");

        when(userRepository.findForUpdateById(1L))
                .thenReturn(Optional.of(admin));
        when(gymRepository.save(any(Gym.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        gymService.createGym(new CreateGymRequest("Otro Gym", 1L));

        ArgumentCaptor<Gym> saved = ArgumentCaptor.forClass(Gym.class);
        verify(gymRepository).save(saved.capture());
        assertSame(admin, saved.getValue().getOwner());
        // Hasta que exista la selección de gimnasio, el login sigue usando la asignación actual
        assertEquals("gym_existing", admin.getTenant());
        assertNull(admin.getGym());
        verify(tenantProvisioningService).createTenant(saved.getValue().getSchemaName());
    }

    @Test
    void shouldRejectASuperAdminAsOwner() {

        User superAdmin = new User();
        superAdmin.setId(1L);
        superAdmin.setRole(Role.SUPERADMIN);

        when(userRepository.findForUpdateById(1L))
                .thenReturn(Optional.of(superAdmin));

        assertThrows(BadRequestException.class,
                () -> gymService.createGym(new CreateGymRequest("WOD Gym", 1L)));

        verify(gymRepository, never()).save(any(Gym.class));
        verifyNoInteractions(tenantProvisioningService);
    }

    @Test
    void shouldGenerateDistinctValidSchemasForLongNamesWithSamePrefix() {

        User admin = new User();
        admin.setId(1L);
        admin.setRole(Role.ADMIN);

        when(userRepository.findForUpdateById(1L))
                .thenReturn(Optional.of(admin));
        when(gymRepository.save(any(Gym.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        String prefix = "a".repeat(70);
        gymService.createGym(new CreateGymRequest(prefix + " norte", 1L));
        admin.setGym(null);
        admin.setTenant(null);
        gymService.createGym(new CreateGymRequest(prefix + " sur", 1L));

        ArgumentCaptor<String> schemas = ArgumentCaptor.forClass(String.class);
        verify(tenantProvisioningService, times(2)).createTenant(schemas.capture());

        // PostgreSQL trunca identificadores a 63 bytes: cada esquema debe entrar completo
        schemas.getAllValues().forEach(schema ->
                assertTrue(schema.matches("^[a-z][a-z0-9_]{0,62}$"), schema));
        assertNotEquals(schemas.getAllValues().get(0), schemas.getAllValues().get(1));
    }

    @Test
    void shouldRejectDuplicatedGymName() {

        User admin = new User();
        admin.setId(1L);
        admin.setRole(Role.ADMIN);

        when(userRepository.findForUpdateById(1L))
                .thenReturn(Optional.of(admin));
        when(gymRepository.existsByNameIgnoreCase("WOD Gym"))
                .thenReturn(true);

        assertThrows(ConflictException.class,
                () -> gymService.createGym(new CreateGymRequest("WOD Gym", 1L)));

        verifyNoInteractions(tenantProvisioningService);
    }

    @Test
    void shouldThrowExceptionIfAdminDoesNotExist() {

        CreateGymRequest request = new CreateGymRequest();
        request.setName("WOD Gym");
        request.setAdminUserId(99L);

        when(userRepository.findForUpdateById(99L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> gymService.createGym(request));

        verifyNoInteractions(tenantProvisioningService);
    }
}
