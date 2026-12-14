FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY domain/pom.xml domain/pom.xml
COPY app/pom.xml app/pom.xml
COPY domain/src domain/src
COPY app/src app/src
RUN mvn -B -ntp -pl app -am -DskipTests package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN useradd --system --uid 10001 app
COPY --from=build /src/app/target/moonrent-app-*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
