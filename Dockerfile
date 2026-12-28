# Builds the API and runs it on Java 25. Render sets PORT; the app listens on it (application.properties).
# The settings the app needs are listed in .env.example and the README.

# --- Build ------------------------------------------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
# Dependencies first, so a code change does not download them all again
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Tests need Docker for their database, which a Docker build does not have. Run "mvn verify" before you merge.
RUN mvn -B -q package -DskipTests

# --- Run --------------------------------------------------------------------------------------------------------------
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 1001 gaze
COPY --from=build --chown=gaze /build/target/quarkus-app/lib/ ./lib/
COPY --from=build --chown=gaze /build/target/quarkus-app/*.jar ./
COPY --from=build --chown=gaze /build/target/quarkus-app/app/ ./app/
COPY --from=build --chown=gaze /build/target/quarkus-app/quarkus/ ./quarkus/
USER gaze
ENV PORT=8080
EXPOSE 8080
# Lets the JVM use most of a small instance's memory instead of a quarter of it
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/quarkus-run.jar"]
