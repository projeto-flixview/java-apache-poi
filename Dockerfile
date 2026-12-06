FROM eclipse-temurin:26-jre-resolute

WORKDIR /app

COPY target/FlixView.jar /app/FlixView.jar

ENTRYPOINT ["java", "-jar", "/app/FlixView.jar"]
