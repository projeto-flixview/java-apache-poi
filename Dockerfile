FROM maven:3.9-eclipse-temurin-26 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn clean package -DskipTests

FROM eclipse-temurin:26-jre-resolute

WORKDIR /app

COPY --from=build /app/target/FlixView.jar /app/FlixView.jar

ENTRYPOINT ["java", "-jar", "/app/FlixView.jar"]
