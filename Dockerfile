# ============================================================================
# SafeMama.AI API — Image de production
# Build multi-étage : compilateur (Maven + JDK 21) -> runtime léger (JRE 21)
# Build :  docker build -t safemama-api:4.0.0 .
# Lancement: see docker-compose.yml (PostgreSQL 17 + service API)
# ============================================================================

# ---- Étape 1 : construction ------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Cache des dépendances (layer séparé pour accélérer les rebuilds)
COPY pom.xml ./
RUN mvn -B -ntp -DskipTests dependency:go-offline || true

COPY src ./src
RUN mvn -B -ntp clean package -DskipTests

# ---- Étape 2 : runtime ------------------------------------------------------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Utilisateur non-root pour le runtime
RUN groupadd -r safemama && useradd -r -g safemama safemama

COPY --from=build --chown=safemama:safemama /app/target/safemama-api-*.jar app.jar

USER safemama
EXPOSE 8080

# Sonde de vivacité standard (non-bloquant : l'API n'expose pas /actuator)
ENTRYPOINT ["java", "-jar", "app.jar"]
