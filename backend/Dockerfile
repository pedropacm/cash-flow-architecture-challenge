FROM eclipse-temurin:21-jdk-jammy AS build
ARG SERVICE
WORKDIR /workspace
COPY . .
RUN ./mvnw -B -ntp -pl "${SERVICE}" -am package

FROM eclipse-temurin:21-jre-jammy
ARG SERVICE
WORKDIR /app
COPY --from=build /workspace/${SERVICE}/target/${SERVICE}.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]
