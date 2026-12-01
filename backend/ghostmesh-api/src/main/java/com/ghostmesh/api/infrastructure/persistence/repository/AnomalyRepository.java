package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.AnomalyEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

import java.util.UUID;

public interface AnomalyRepository extends ReactiveCrudRepository<AnomalyEntity, UUID> {
    Flux<AnomalyEntity> findTop100ByOrganizationIdAndEnvironmentIdOrderByDetectedAtDesc(
            UUID organizationId, UUID environmentId);
    Flux<AnomalyEntity> findTop50ByOrganizationIdAndEnvironmentIdAndServiceNameOrderByDetectedAtDesc(
            UUID organizationId, UUID environmentId, String serviceName);
}
