FROM maven:3.8.6-eclipse-temurin-17
WORKDIR /lab
COPY . .
# VULN-DOCKER-01 : build en une étape, root, contexte intégral.
RUN ./mvnw -B -DskipTests package
# VULN-DOCKER-02 : secret fictif présent dans la couche de l'image.
ENV LAB_IMAGE_SECRET=e9308feff0fda8acb42ae188c904fdbc85b0d1f3a09b9489
EXPOSE 8080
CMD ["java", "-jar", "target/tasks-lab-0.0.1-SNAPSHOT.jar"]
