FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .

RUN mvn dependency:go-offline

COPY src ./src

RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine AS runner

WORKDIR /app

COPY --from=build /app/target/order-service-0.0.1-SNAPSHOT.jar ./order-service.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "order-service.jar"]