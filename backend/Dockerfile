FROM maven:3.9.11-eclipse-temurin-17@sha256:e4a7ace3dc0d645ed97f8d9ad0b0d3f0b14fa8d150138f27f116d7105a639b82 AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
COPY lab-files lab-files
RUN ./mvnw -B --no-transfer-progress -DskipTests package

# Only the packaged application and its lab file are copied into the runtime.
# No Maven, sources, or Dockerfile-injected secret remain in this final stage.
FROM gcr.io/distroless/java17-debian12:nonroot@sha256:06484c2a9dcc9070aeafbc0fe752cb9f73bc0cea5c311f6a516e9010061998ad
WORKDIR /app
COPY --from=build --chown=65532:65532 /workspace/target/tasks-lab-0.0.1-SNAPSHOT.jar /app/tasks-lab.jar
COPY --from=build --chown=65532:65532 /workspace/lab-files /app/lab-files
USER 65532:65532
EXPOSE 8080
ENTRYPOINT ["/usr/bin/java", "-jar", "/app/tasks-lab.jar"]
