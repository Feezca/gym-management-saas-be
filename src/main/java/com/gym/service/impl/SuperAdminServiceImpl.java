package com.gym.service.impl;

import com.gym.exception.ConflictException;
import com.gym.dto.request.CreateUserRequest;
import com.gym.dto.response.UserResponse;
import com.gym.domain.public_.entity.User;
import com.gym.enums.Role;
import com.gym.mapper.UserMapper;
import com.gym.repository.public_.UserRepository;
import com.gym.service.SuperAdminService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@Slf4j
public class SuperAdminServiceImpl implements SuperAdminService {

    private final UserRepository userRepository;
    private final PasswordEncoder encoder;

    public SuperAdminServiceImpl(UserRepository userRepository, PasswordEncoder encoder) {

        this.userRepository = userRepository;
        this.encoder = encoder;
    }

    @Override
    public UserResponse createAdmin(CreateUserRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Email already registered: " + request.getEmail());
        }

        User admin = new User();
        admin.setName(request.getName());
        admin.setEmail(request.getEmail());
        admin.setPassword(encoder.encode(request.getPassword()));
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setCreatedAt(LocalDateTime.now());
        userRepository.save(admin);
        log.debug("admin user created with id: {}", admin.getId());

        return UserMapper.userToUserResponse(admin);

    }


}
