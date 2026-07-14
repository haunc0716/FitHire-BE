# =========================================================
# FitHire Backend - Multi-stage Production Dockerfile
# =========================================================
# Stage 1: Build the application using Maven with JDK 17
# Stage 2: Run the application on a slim JRE 17 image
# =========================================================

# ----------- Stage 1: BUILD -----------
FROM maven:3.9.9-eclipse-temurin-17 AS build
LABEL stage=build
LABEL maintainer="haunc0716"

# Set working directory inside the container
WORKDIR /app

# Copy pom.xml first to leverage Docker layer cache for dependencies
COPY pom.xml ./
COPY mvnw ./
COPY .mvn .mvn

# Pre-download dependencies (cached unless pom.xml changes)
RUN chmod +x mvnw && \
    ./mvnw dependency:go-offline -B -q || \
    mvn dependency:go-offline -B -q

# Copy the rest of the source code
COPY src ./src

# Build the project, skip tests for faster image build
RUN ./mvnw clean package -DskipTests -B \
    || mvn clean package -DskipTests -B

# ----------- Stage 2: RUNTIME -----------
FROM eclipse-temurin:17-jre-jammy AS runtime
LABEL stage=runtime
LABEL maintainer="haunc0716"
LABEL description="FitHire Backend - Spring Boot 4.0.5 + PostgreSQL"

# Set environment variables
ENV LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    JAVA_OPTS="" \
    SPRING_PROFILES_ACTIVE=prod

# Install curl/fonts for healthcheck and Vietnamese PDF export, then create a non-root user
RUN apt-get update && \
    apt-get install -y --no-install-recommends curl ca-certificates fonts-dejavu-core && \
    rm -rf /var/lib/apt/lists/* && \
    groupadd -r appgroup && \
    useradd -r -g appgroup -d /app -s /sbin/nologin appuser

WORKDIR /app

# Copy the jar from the build stage (Spring Boot Maven plugin creates a fat jar)
COPY --from=build /app/target/*.jar app.jar

# Create directory for audio uploads and grant ownership
RUN mkdir -p /app/uploads/mock-interview-audio && \
    chown -R appuser:appgroup /app

# Switch to non-root user for security
USER appuser

# Expose the application port
EXPOSE 8080

# Healthcheck: call the actuator/health endpoint (or root if actuator is not exposed)
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD curl -fsS http://localhost:8080/actuator/health || \
        curl -fsS http://localhost:8080/swagger-ui.html || \
        exit 1

# Entrypoint with sensible JVM defaults for containers
ENTRYPOINT ["sh", "-c", "exec java \
    -XX:+UseContainerSupport \
    -XX:MaxRAMPercentage=75.0 \
    -XX:+UseG1GC \
    -XX:+ExitOnOutOfMemoryError \
    -Djava.security.egd=file:/dev/./urandom \
    $JAVA_OPTS \
    -jar /app/app.jar"]
