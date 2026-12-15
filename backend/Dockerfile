FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml maven-settings.xml ./
COPY src src
RUN --mount=type=cache,target=/root/.m2/repository mvn -s maven-settings.xml -B verify

FROM eclipse-temurin:21-jre-jammy
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /build/target/recording-studio-api-1.0.0.jar app.jar
ENTRYPOINT ["java","-jar","app.jar"]
