package com.gym.service.gym.impl;

import com.gym.dto.request.CreateGymRequest;
import com.gym.dto.response.CreateGymResponse;
import com.gym.domain.public_.entity.Gym;
import com.gym.domain.public_.entity.User;
import com.gym.enums.Role;
import com.gym.exception.ResourceNotFoundException;
import com.gym.exception.BadRequestException;
import com.gym.exception.ConflictException;
import com.gym.repository.public_.GymRepository;
import com.gym.repository.public_.UserRepository;
import com.gym.service.gym.GymService;
import com.gym.service.provisioning.TenantProvisioningService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class GymServiceImpl implements GymService {

    private final GymRepository repository;
    private final UserRepository userRepository;
    private final TenantProvisioningService tenantProvisioningService;
    public GymServiceImpl(GymRepository repository, UserRepository userRepository,
                          TenantProvisioningService tenantProvisioningService) {

        this.repository = repository;
        this.userRepository = userRepository;
        this.tenantProvisioningService = tenantProvisioningService;
    }

    @Transactional
    @Override
    public CreateGymResponse createGym(CreateGymRequest request) {

        User owner = userRepository.findForUpdateById(request.getAdminUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + request.getAdminUserId()));

        if (owner.getRole() == Role.SUPERADMIN) {
            throw new BadRequestException("A SUPERADMIN cannot own a gym");
        }

        if (repository.existsByNameIgnoreCase(request.getName())) {
            throw new ConflictException("Gym name already exists");
        }

        // No se deriva del nombre comercial: PostgreSQL trunca identificadores a 63 bytes
        String schema = "gym_" + UUID.randomUUID().toString().replace("-", "");

        // 1. Registrar el gym en public
        Gym gym = new Gym();
        gym.setName(request.getName());
        gym.setSchemaName(schema);
        gym.setOwner(owner);
        gym.setCreatedAt(LocalDateTime.now());

        Gym savedGym = repository.save(gym);

        // 2. Solo el primer gym queda asignado a la cuenta: el login todavía usa un único tenant,
        // y pisarlo le quitaría el acceso al gimnasio actual
        if (owner.getTenant() == null && owner.getGym() == null) {
            owner.setGym(savedGym);
            owner.setTenant(schema);
            userRepository.save(owner);
        }

        // Los errores de base aparecen antes de crear el esquema
        repository.flush();

        // 3. Crear el esquema con Flyway. Corre fuera de la transacción, por eso va al final:
        // si falla, se deshacen gym y usuario (puede quedar un esquema parcial sin referencias)
        tenantProvisioningService.createTenant(schema);

        CreateGymResponse response = new CreateGymResponse();
        response.setId(savedGym.getId());
        response.setName(savedGym.getName());
        response.setAdminUserId(savedGym.getOwner().getId());

        return response;
    }

}
