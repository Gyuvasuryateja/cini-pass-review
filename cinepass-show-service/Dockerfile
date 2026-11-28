FROM eclipse-temurin:21-jre-alpine
LABEL maintainer="CinePass Team"
WORKDIR /app
COPY target/*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]
