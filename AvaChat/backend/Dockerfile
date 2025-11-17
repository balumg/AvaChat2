# Use official OpenJDK 21 image
FROM openjdk:21-jdk-slim

# Set working directory
WORKDIR /app

# Copy backend files
COPY . .

# Download JSON library if not included in Maven
RUN mvn dependency:resolve

# Build the project
RUN mvn clean package

# Expose the port Ava runs on
EXPOSE 8080

# Run Ava
CMD ["java", "-cp", "target/ava-backend-1.0-SNAPSHOT.jar:target/dependency/*", "AvaServerStream"]
