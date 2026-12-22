# Build context: radice del repository (servono backend/ e ml/models/)
# docker build -f backend/Dockerfile -t performance-meter-backend .

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY backend/pom.xml backend/pom.xml
RUN mvn -q -f backend/pom.xml dependency:go-offline
COPY backend/src backend/src
RUN mvn -q -f backend/pom.xml -DskipTests package && cp backend/target/*.jar /app.jar

# runtime su glibc (ONNX Runtime usa librerie native non compatibili con musl/alpine)
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 pm
WORKDIR /app
COPY --from=build /app.jar /app/app.jar
COPY ml/models /app/models
ENV PM_MODELS_DIR=/app/models \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
USER pm
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
