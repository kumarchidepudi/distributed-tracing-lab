FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY order-service/pom.xml order-service/pom.xml
COPY greeting-service/pom.xml greeting-service/pom.xml
COPY order-service/src/ order-service/src/
COPY greeting-service/src/ greeting-service/src/
RUN mvn -B -DskipTests -pl order-service -am package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/order-service/target/order-service-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
