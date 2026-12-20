# Stage 1: build and run the full verification suite (unit + MockMvc + ArchUnit)
FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B clean verify

# Stage 2: small JRE-only runtime, non-root user, no build tools or sources
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
COPY --from=builder /workspace/target/dam-media-vault-*.jar app.jar
EXPOSE 8080
USER 1001
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
