FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /build
COPY backend/gradlew backend/build.gradle backend/settings.gradle ./
COPY backend/gradle/wrapper/ gradle/wrapper/
COPY backend/src/main/ src/main/
RUN --mount=type=cache,target=/root/.gradle sh gradlew --no-daemon bootJar

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /build/build/libs/*.jar app.jar
COPY src/data/problem-catalog.json /app/data/problem-catalog.json
ENV CATALOG_PATH=/app/data/problem-catalog.json
USER 10001:10001
ENTRYPOINT ["java", "-Xmx320m", "-XX:+UseSerialGC", "-jar", "/app/app.jar"]
