package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.AlertEntity;
import com.ghostmesh.api.infrastructure.persistence.entity.AlertRuleEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface AlertRepository extends ReactiveCrudRepository<AlertEntity, UUID> {
    Flux<AlertEntity> findTop100ByOrganizationIdAndEnvironmentIdOrderByCreatedAtDesc(
            UUID organizationId, UUID environmentId);
    Mono<AlertEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
