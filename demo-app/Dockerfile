# ---- Build stage: compile the app ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

COPY .mvn .mvn
COPY mvnw pom.xml ./
# Windows line endings would break the Maven wrapper inside Linux
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
# Download dependencies first, so rebuilds are fast when only the code changes
RUN ./mvnw -B -q dependency:go-offline || true

COPY src src
RUN ./mvnw -B -q package -DskipTests -Djacoco.skip=true

# ---- Run stage: a smaller image with only what is needed to run ----
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN useradd --system --create-home appuser
COPY --from=build /app/target/*.jar app.jar
USER appuser

ENTRYPOINT ["java", "-jar", "app.jar"]