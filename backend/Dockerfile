# ---- Étape 1 : build ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
# Réessaie les téléchargements Maven en cas de coupure réseau ponctuelle
ENV MAVEN_OPTS="-Dmaven.wagon.http.retryHandler.count=5"
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw
RUN for i in 1 2 3 4 5; do \
      ./mvnw -B -q dependency:go-offline && exit 0; \
      echo "Telechargement Maven echoue (essai $i/5), nouvel essai dans 15 s"; \
      sleep 15; \
    done; \
    exit 1
COPY src/ src/
RUN for i in 1 2 3; do \
      ./mvnw -B -q package -DskipTests && exit 0; \
      echo "Build Maven echoue (essai $i/3), nouvel essai dans 15 s"; \
      sleep 15; \
    done; \
    exit 1

# ---- Étape 2 : exécution ----
FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get upgrade -y --no-install-recommends \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --create-home --uid 1001 appuser
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
USER appuser
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD curl -fs http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]