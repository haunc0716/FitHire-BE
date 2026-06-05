# FitHire Backend

Spring Boot 4.0.5 + Java 17 + PostgreSQL 16 + Docker.

## Quick links
- **Docker / local dev guide:** `README_DOCKER.md`
- **VPS deploy guide:** `deploy/README.md`
- **Architecture & code style:** `NOTE.md`

## Tech stack
- Spring Boot 4.0.5, Spring Data JPA, Spring Security, JWT
- PostgreSQL 16 (production via Docker volume)
- Maven wrapper (`./mvnw`)
- Docker multi-stage build

## Run locally (dev)
```bash
./mvnw spring-boot:run
```

## Run with Docker (full stack)
```bash
docker compose --env-file .env.docker up -d --build
```

See `deploy/README.md` for VPS deployment instructions.
