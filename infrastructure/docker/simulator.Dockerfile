# Multi-stage Dockerfile for GhostMesh Simulator Services
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
ARG SERVICE_MODULE
WORKDIR /workspace

COPY pom.xml .
COPY account-service/pom.xml account-service/pom.xml
COPY payment-service/pom.xml payment-service/pom.xml
COPY order-service/pom.xml order-service/pom.xml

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
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
