FROM eclipse-temurin:17-jdk-jammy

WORKDIR /app

COPY target/wallet-service-1.0.0.jar app.jar

# Create a non-root user to run the application
RUN groupadd -r appuser && useradd -r -g appuser appuser
RUN chown -R appuser:appuser /app
USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]