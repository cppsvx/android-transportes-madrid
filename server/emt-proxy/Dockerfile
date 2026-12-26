# First run `./gradlew :server:emt-proxy:installDist`. See README.md.
FROM eclipse-temurin:25-jre-alpine
COPY build/install/emt-proxy /app
USER nobody
EXPOSE 8080
CMD ["sh", "/app/bin/emt-proxy"]
