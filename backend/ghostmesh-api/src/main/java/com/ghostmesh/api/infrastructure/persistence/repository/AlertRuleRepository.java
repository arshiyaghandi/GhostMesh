package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.AlertRuleEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

import java.util.UUID;

public interface AlertRuleRepository extends ReactiveCrudRepository<AlertRuleEntity, UUID> {
    Flux<AlertRuleEntity> findByOrganizationIdAndEnvironmentId(UUID organizationId, UUID environmentId);
}
