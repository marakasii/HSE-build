FROM gradle:9.4.0-jdk25 AS build
USER root
ENV GRADLE_USER_HOME=/root/.gradle
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.gradle,sharing=locked \
    gradle --no-daemon :store:bootJar -x test

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /workspace/store/build/libs/store.jar /app/service.jar
COPY docker/healthcheck.sh /app/healthcheck.sh
HEALTHCHECK --interval=5s --timeout=3s --retries=20 CMD ["bash", "/app/healthcheck.sh", "8081"]
ENTRYPOINT ["java", "-jar", "/app/service.jar"]
