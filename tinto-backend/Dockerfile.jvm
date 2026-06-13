# Stage 1: Build stage
FROM eclipse-temurin:25-jdk AS builder

WORKDIR /build

# Copy Gradle wrapper and configurations
COPY gradlew /build/
COPY gradle/ /build/gradle/
COPY settings.gradle build.gradle gradle.properties /build/

# Copy all source modules
COPY src /build/src
COPY scripts /build/scripts

# Build the Quarkus application (skipping tests)
RUN ./gradlew build -x test --no-daemon

# Stage 2: Production runtime stage
FROM eclipse-temurin:25-jre

WORKDIR /deployments

# Copy built Quarkus runner and lib directories
COPY --from=builder /build/build/quarkus-app/lib/ /deployments/lib/
COPY --from=builder /build/build/quarkus-app/*.jar /deployments/
COPY --from=builder /build/build/quarkus-app/app/ /deployments/app/
COPY --from=builder /build/build/quarkus-app/quarkus/ /deployments/quarkus/

EXPOSE 8080

ENV JAVA_OPTS_APPEND="-Dquarkus.http.host=0.0.0.0 -Djava.util.logging.manager=org.jboss.logmanager.LogManager"

ENTRYPOINT ["java", "-jar", "/deployments/quarkus-run.jar"]
