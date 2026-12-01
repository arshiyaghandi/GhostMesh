# Docker & Infrastructure Setup

## Prerequisites
- Docker Engine / Docker Desktop
- Docker Compose v2+

## Starting the Full Stack
1. Copy `.env.example` to `.env` and adjust any ports or secrets:
   ```bash
   cp .env.example .env
   ```
2. Validate the Compose configuration:
   ```bash
   docker compose config -q
   ```
3. Build and start all services:
   ```bash
   docker compose up --build -d
   ```

## Readiness & Health Checks
- PostgreSQL: `pg_isready`
- Redis: `redis-cli ping`
- Kafka (KRaft): `kafka-topics.sh --list`
- Backend & Simulator Services: Spring Boot Actuator readiness probes (`/actuator/health/readiness`)
- Dashboard: Nginx `/health` endpoint
