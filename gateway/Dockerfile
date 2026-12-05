FROM gradle:9.4.0-jdk25 AS build
USER root
ENV GRADLE_USER_HOME=/root/.gradle
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    gradle --no-daemon :gateway:bootJar -x test

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /workspace/gateway/build/libs/gateway.jar /app/service.jar
COPY docker/healthcheck.sh /app/healthcheck.sh
COPY docker/java-network.properties /app/java-network.properties
HEALTHCHECK --interval=5s --timeout=3s --retries=20 CMD ["bash", "/app/healthcheck.sh", "8080"]
ENTRYPOINT ["java", "-Djava.security.properties=/app/java-network.properties", "-jar", "/app/service.jar"]
