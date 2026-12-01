package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.IncidentEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface IncidentRepository extends ReactiveCrudRepository<IncidentEntity, UUID> {
    Flux<IncidentEntity> findTop50ByOrganizationIdAndEnvironmentIdOrderByCreatedAtDesc(
            UUID organizationId, UUID environmentId);
    Mono<IncidentEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
