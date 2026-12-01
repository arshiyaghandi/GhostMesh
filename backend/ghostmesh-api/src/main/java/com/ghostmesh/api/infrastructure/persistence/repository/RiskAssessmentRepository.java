package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.RiskAssessmentEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

import java.util.UUID;

public interface RiskAssessmentRepository extends ReactiveCrudRepository<RiskAssessmentEntity, UUID> {
    Flux<RiskAssessmentEntity> findTop50ByOrganizationIdAndEnvironmentIdOrderByAssessedAtDesc(
            UUID organizationId, UUID environmentId);
}
