# syntax=docker/dockerfile:1

###############################################################################
# Stage 1 — сборка jar (Maven 3.9 + Temurin JDK 21)
###############################################################################
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp clean package -DskipTests

###############################################################################
# Stage 2 — лёгкий runtime (JRE)
###############################################################################
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app

# curl для HEALTHCHECK (в базовом JRE его нет)
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

ENV JAVA_OPTS=""

COPY --from=build /app/target/authmax-*.jar app.jar

EXPOSE 8080

# /actuator/health публичен (app.security.public-paths); схему поднимает Flyway на старте
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=5 \
  CMD curl -fsS http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1

# exec → JVM = PID 1, корректный SIGTERM/graceful shutdown
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
