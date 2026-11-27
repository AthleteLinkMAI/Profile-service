FROM maven:3.9.13-eclipse-temurin-25 AS build
WORKDIR /app

# Resolve dependencies first so they are cached between builds
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src src
# Tests run in the CI "test" stage, so they are skipped here
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app

# Wildcard avoids depending on the artifactId/version in pom.xml
COPY --from=build /app/target/*.jar /app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app.jar"]
