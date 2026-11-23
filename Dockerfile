# Etapa 1: compilación con Maven y JDK 25
FROM maven:3.9-eclipse-temurin-25 AS compilacion
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package && cp target/sice-backend-*.jar app.jar

# Etapa 2: imagen de ejecución mínima, sin privilegios de root
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S sice && adduser -S sice -G sice && mkdir -p /data/archivos && chown sice:sice /data/archivos
USER sice
WORKDIR /app
COPY --from=compilacion /app/app.jar app.jar
ENV TZ=America/Lima JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -Duser.timezone=America/Lima"
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s CMD wget -qO- http://127.0.0.1:8080/actuator/health | grep -q UP || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
