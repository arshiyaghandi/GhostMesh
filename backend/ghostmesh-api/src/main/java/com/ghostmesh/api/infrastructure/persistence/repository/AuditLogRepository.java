package com.ghostmesh.api.infrastructure.persistence.repository;

import com.ghostmesh.api.infrastructure.persistence.entity.AuditLogEntity;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;

import java.util.UUID;

public interface AuditLogRepository extends ReactiveCrudRepository<AuditLogEntity, UUID> {
}
