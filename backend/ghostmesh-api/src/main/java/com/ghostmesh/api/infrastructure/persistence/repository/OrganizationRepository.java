package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.OrganizationEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface OrganizationRepository extends ReactiveCrudRepository<OrganizationEntity, UUID> {
    Mono<OrganizationEntity> findBySlug(String slug);
}
