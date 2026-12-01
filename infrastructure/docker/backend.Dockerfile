# Multi-stage Dockerfile for GhostMesh Backend Services
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
ARG SERVICE_MODULE
WORKDIR /workspace

# Copy parent and all module POMs first for better layer caching
COPY pom.xml .
COPY ghostmesh-common/pom.xml ghostmesh-common/pom.xml
COPY ghostmesh-api/pom.xml ghostmesh-api/pom.xml
COPY telemetry-ingestion/pom.xml telemetry-ingestion/pom.xml
COPY stream-processor/pom.xml stream-processor/pom.xml
COPY anomaly-engine/pom.xml anomaly-engine/pom.xml
COPY topology-engine/pom.xml topology-engine/pom.xml
COPY root-cause-engine/pom.xml root-cause-engine/pom.xml
COPY alert-engine/pom.xml alert-engine/pom.xml

# Copy source code
COPY ghostmesh-common/src ghostmesh-common/src
COPY ${SERVICE_MODULE}/src ${SERVICE_MODULE}/src

RUN mvn -pl ${SERVICE_MODULE} -am clean package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine AS runtime
ARG SERVICE_MODULE
RUN apk add --no-cache curl && \
    addgroup -S ghostmesh && adduser -S ghostmesh -G ghostmesh

WORKDIR /app
COPY --from=builder /workspace/${SERVICE_MODULE}/target/*.jar app.jar
RUN chown -R ghostmesh:ghostmesh /app

USER ghostmesh
ENTRYPOINT ["java", "-XX:+UseZGC", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
