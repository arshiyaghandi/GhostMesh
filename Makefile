.PHONY: help build test test-backend test-frontend up down logs ps clean

help:
	@echo "GhostMesh Developer Commands:"
	@echo "  make build          - Build all backend Maven modules and frontend"
	@echo "  make test           - Run all backend and frontend tests"
	@echo "  make up             - Start full GhostMesh stack with Docker Compose"
	@echo "  make down           - Stop and remove containers"
	@echo "  make logs           - Tail Docker Compose logs"
	@echo "  make ps             - Show running container status"
	@echo "  make clean          - Clean Maven and frontend build artifacts"

build:
	cd backend && mvn clean package -DskipTests
	cd simulator && mvn clean package -DskipTests
	cd frontend/dashboard && npm ci && npm run build

test: test-backend

test-backend:
	cd backend && mvn test
	cd simulator && mvn test

test-frontend:
	cd frontend/dashboard && npm test

up:
	docker compose up --build -d

down:
	docker compose down

logs:
	docker compose logs -f --tail=100

ps:
	docker compose ps

clean:
	cd backend && mvn clean
	cd simulator && mvn clean
