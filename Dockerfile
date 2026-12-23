# syntax=docker/dockerfile:1.7
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
ARG TARGET_MODULE
ARG SKIP_TESTS=true
RUN --mount=type=cache,target=/root/.m2 mvn -B -DskipTests=${SKIP_TESTS} package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/discovery-server/target/discovery-server-1.0.0-SNAPSHOT.jar /app/discovery-server.jar
COPY --from=build /workspace/api-gateway/target/api-gateway-1.0.0-SNAPSHOT.jar /app/api-gateway.jar
COPY --from=build /workspace/product-service/target/product-service-1.0.0-SNAPSHOT.jar /app/product-service.jar
COPY --from=build /workspace/inventory-service/target/inventory-service-1.0.0-SNAPSHOT.jar /app/inventory-service.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70"]
CMD ["-jar", "/app/discovery-server.jar"]
