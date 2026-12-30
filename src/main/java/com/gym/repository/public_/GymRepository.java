package com.gym.repository.public_;

import com.gym.domain.public_.entity.Gym;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface GymRepository extends JpaRepository<Gym, Long> {
    Optional<Gym> findBySchemaName(String schemaName);
    boolean existsByNameIgnoreCase(String name);
}
