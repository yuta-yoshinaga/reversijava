FROM maven:3-eclipse-temurin-21 AS build

WORKDIR /build
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY src/ ./src/
COPY WebContent/ ./WebContent/
RUN mvn -B -ntp package -DskipTests

FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S reversi && adduser -S -G reversi reversi \
    && mkdir -p /app /tmp/tomcat \
    && chown reversi:reversi /app /tmp/tomcat
WORKDIR /tmp/tomcat
COPY --from=build --chown=reversi:reversi /build/target/dependency/webapp-runner.jar /app/webapp-runner.jar
COPY --from=build --chown=reversi:reversi /build/target/*.war /app/app.war
USER reversi
ENV PORT=8080
EXPOSE 8080
CMD ["sh", "-c", "exec java -XX:MaxRAMPercentage=70 -XX:+UseSerialGC -jar /app/webapp-runner.jar --port \"$PORT\" /app/app.war"]
