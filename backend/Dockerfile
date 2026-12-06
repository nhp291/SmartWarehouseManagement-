FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S iscms && adduser -S iscms -G iscms
COPY --from=builder /app/target/*.jar app.jar
USER iscms
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
