# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jdk-jammy AS build
ARG SERVICE
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,id=cash-flow-maven,target=/root/.m2,sharing=locked \
    ./build-with-wrapper.sh -pl "${SERVICE}" -am package

FROM eclipse-temurin:21-jre-jammy
ARG SERVICE
WORKDIR /app
COPY --from=build /workspace/${SERVICE}/target/${SERVICE}.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]
