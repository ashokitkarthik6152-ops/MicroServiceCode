# Generic multi-stage build for any module in this Maven reactor.
# The build stage is identical for every service, so BuildKit builds it ONCE
# and reuses the cache; only the final stage differs per MODULE.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY discovery-server discovery-server
COPY config-server config-server
COPY api-gateway api-gateway
COPY auth-service auth-service
COPY product-service product-service
COPY order-service order-service
COPY notification-service notification-service
RUN mvn -q -DskipTests package

FROM eclipse-temurin:17-jre
# Which module's jar to run (e.g. api-gateway).
ARG MODULE
ENV MODULE=${MODULE}
WORKDIR /app
COPY --from=build /app/${MODULE}/target/${MODULE}-1.0.0.jar /app/app.jar
# Modest heap so all 7 services fit on a small/free VM.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar /app/app.jar"]
