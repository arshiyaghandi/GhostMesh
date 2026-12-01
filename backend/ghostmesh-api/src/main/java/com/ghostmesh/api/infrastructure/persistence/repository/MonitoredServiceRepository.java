package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.MonitoredServiceEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface MonitoredServiceRepository extends ReactiveCrudRepository<MonitoredServiceEntity, UUID> {
    Flux<MonitoredServiceEntity> findByOrganizationIdAndEnvironmentId(UUID organizationId, UUID environmentId);
    Mono<MonitoredServiceEntity> findByOrganizationIdAndEnvironmentIdAndServiceName(
            UUID organizationId, UUID environmentId, String serviceName);
    Mono<MonitoredServiceEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
