package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.EnvironmentEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface EnvironmentRepository extends ReactiveCrudRepository<EnvironmentEntity, UUID> {
    Flux<EnvironmentEntity> findByOrganizationId(UUID organizationId);
    Mono<EnvironmentEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
