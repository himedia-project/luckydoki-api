# syntax=docker/dockerfile:1

# 1단계: 의존성 캐싱 (Gradle Wrapper + 빌드 스크립트만 먼저 복사)
FROM eclipse-temurin:17-jdk-alpine AS dependencies
WORKDIR /app

COPY gradle ./gradle
COPY gradlew build.gradle settings.gradle ./
RUN sed -i 's/\r$//' gradlew && chmod +x ./gradlew

# BuildKit 캐시 마운트로 의존성 재다운로드 방지
RUN --mount=type=cache,target=/root/.gradle/caches \
    --mount=type=cache,target=/root/.gradle/wrapper \
    ./gradlew dependencies --no-daemon --parallel --configure-on-demand

# 2단계: 소스코드 빌드
FROM dependencies AS build
COPY src ./src

# 빌드 성능 최적화 옵션 + BuildKit 캐시 재사용
RUN --mount=type=cache,target=/root/.gradle/caches \
    --mount=type=cache,target=/root/.gradle/wrapper \
    ./gradlew bootJar -x test \
    --no-daemon \
    --parallel \
    --configure-on-demand \
    --build-cache

# 3단계: 경량 실행 이미지 (Alpine JRE 17 + 비root 사용자)
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# 타임존(Asia/Seoul) 설정
RUN apk add --no-cache tzdata
ENV TZ=Asia/Seoul

# 보안을 위한 비root 사용자 및 로그 디렉토리 생성
RUN addgroup -g 1001 -S appuser && \
    adduser -u 1001 -S appuser -G appuser && \
    mkdir -p /app/logs && \
    chown -R appuser:appuser /app

# 빌드된 JAR 파일 복사 (소유권 appuser 지정)
COPY --from=build --chown=appuser:appuser /app/build/libs/*.jar app.jar

USER appuser

EXPOSE 8080
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-Duser.timezone=Asia/Seoul", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
