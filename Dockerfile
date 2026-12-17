FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY gradlew .
COPY gradle ./gradle
COPY build.gradle .
COPY settings.gradle .

RUN chmod +x gradlew

RUN --mount=type=cache,target=/home/gradle/.gradle/caches \
    ./gradlew dependencies --no-daemon

COPY ./src ./src

RUN --mount=type=cache,target=/home/gradle/.gradle/caches \
    ./gradlew clean build -x test --no-daemon

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

COPY --from=build /app/src/main/resources/certs /app/src/main/resources/certs
COPY --from=build /app/build/libs/*.jar app.jar
RUN addgroup -S cohab && adduser -S cohab-family -G cohab && \
    chown -R cohab-family:cohab /app/src && \
    chmod 755 /app/src

USER cohab

ENTRYPOINT ["java","-jar","app.jar"]