# Imagen para desplegar la versión web en la nube (Railway, Render, Fly.io...).
# 1) Compila con Maven  2) Ejecuta solo el .jar con Java 17 (imagen liviana).
FROM maven:3.9-eclipse-temurin-17 AS compilacion
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
COPY database ./database
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
# Usuario sin privilegios: si alguien comprometiera la app, no sería root en el contenedor
RUN useradd --system --uid 1001 hotel
COPY --from=compilacion /app/target/sistema-reservas-hotel-1.0.0.jar app.jar
USER hotel
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -Djava.security.egd=file:/dev/./urandom"
EXPOSE 8080
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
