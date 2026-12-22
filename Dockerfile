FROM eclipse-temurin:21-jdk-jammy AS build

WORKDIR /workspace

COPY .mvn .mvn
COPY mvnw pom.xml ./

RUN chmod +x mvnw \
    && ./mvnw -B -DskipTests dependency:go-offline

COPY src src

RUN ./mvnw -B -DskipTests clean package \
    && find target -maxdepth 1 -type f -name "*.jar" ! -name "*.original" -exec cp {} target/app.jar \;

FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

COPY --from=build /workspace/target/app.jar app.jar

RUN addgroup --system --gid 10001 spring \
    && adduser --system --uid 10001 --ingroup spring --home /app spring \
    && chown 10001:10001 /app/app.jar

USER spring:spring

EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
