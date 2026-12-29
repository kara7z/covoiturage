# syntax=docker/dockerfile:1

# ---- Dev stage:
FROM maven:3.9-eclipse-temurin-21 AS dev
WORKDIR /build
COPY pom.xml .
COPY src ./src

# ---- Build stage:
FROM dev AS build
RUN mvn -B -ntp clean package -DskipTests

# ---- Runtime stage ----
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring \
    && mkdir -p /var/log/covo && chown spring:spring /var/log/covo
USER spring:spring

COPY --from=build --chown=spring:spring /build/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
