# Database Entity-Relationship Diagram (PostgreSQL)

All tables use `UUID` primary keys and UTC `TIMESTAMPTZ` columns. Multi-tenant isolation is enforced via `(organization_id, environment_id)`.

```mermaid
erDiagram
    organizations ||--o{ environments : contains
    organizations ||--o{ users : has
    environments ||--o{ monitored_services : hosts
    environments ||--o{ service_dependencies : tracks
    environments ||--o{ anomalies : records
    environments ||--o{ risk_assessments : evaluates
    environments ||--o{ incidents : creates
    environments ||--o{ alert_rules : defines
    environments ||--o{ alerts : fires
    alert_rules ||--o{ alerts : triggers
```

## Migrations
Flyway migrations are located in `backend/ghostmesh-api/src/main/resources/db/migration/`:
- `V1__init_schema.sql`: Core multi-tenant tables and indexes.
- `V2__seed_defaults.sql`: Default `GhostMesh Demo` organization, `Production` environment, and baseline alert rules.
