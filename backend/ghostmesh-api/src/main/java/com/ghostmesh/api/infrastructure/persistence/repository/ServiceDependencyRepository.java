package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.ServiceDependencyEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

import java.util.UUID;

public interface ServiceDependencyRepository extends ReactiveCrudRepository<ServiceDependencyEntity, UUID> {
    Flux<ServiceDependencyEntity> findByOrganizationIdAndEnvironmentId(UUID organizationId, UUID environmentId);
}
