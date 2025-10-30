# =================================================================== #
#  Dockerfile for Spring Boot Application (Multi-stage build)         #
# =================================================================== #

# --- Stage 1: Build Stage ---
# Use a base image with Maven and JDK 17 to build the application.
# This stage contains all build dependencies but will be discarded later.
FROM maven:3.9-eclipse-temurin-17 AS builder

# Set the working directory inside the container
WORKDIR /app

# Copy the pom.xml to leverage Docker's layer caching.
# This step is only re-run if the pom.xml changes.
COPY pom.xml .

# Download all dependencies
RUN mvn dependency:go-offline

# Copy the rest of the source code
COPY src ./src

# Package the application, skipping tests as they should be run in a separate CI stage.
# The resulting JAR will be in /app/target/
RUN mvn package -DskipTests

# --- Stage 2: Runtime Stage ---
# Use a lightweight JRE image for the final production image.
# This minimizes the image size and attack surface.
FROM eclipse-temurin:17-jre-jammy

# Set the working directory
WORKDIR /app

# Copy the executable JAR from the builder stage
COPY --from=builder /app/target/*.jar app.jar

# Expose the port the application runs on
EXPOSE 8080

# Set the entrypoint to run the application
# The application will run when the container starts.
ENTRYPOINT ["java", "-jar", "app.jar"]