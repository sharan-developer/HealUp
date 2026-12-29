FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src src
RUN mvn -B -ntp -DskipTests package
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN mkdir -p /app/logs && chown 10001 /app/logs
COPY --from=build /src/target/healup-1.0.jar app.jar
USER 10001
ENTRYPOINT ["java","-jar","app.jar"]
