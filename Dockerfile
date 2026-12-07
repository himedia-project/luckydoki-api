# Stage 1: Build with Gradle 8.12.1 & JDK 17
FROM gradle:8.12.1-jdk17 AS builder
WORKDIR /app

COPY build.gradle settings.gradle ./
COPY gradle ./gradle
RUN gradle dependencies --no-daemon || true

COPY src ./src
RUN gradle bootJar -x test --no-daemon

# Stage 2: Runtime with JRE 17
FROM eclipse-temurin:17-jre
WORKDIR /app

ENV TZ=Asia/Seoul
COPY --from=builder /app/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-Duser.timezone=Asia/Seoul", "-jar", "app.jar"]
