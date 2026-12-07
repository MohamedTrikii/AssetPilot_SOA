# Étape 1 : compiler le projet avec Maven et Java 17
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

# Dépendances en cache (couche réutilisée tant que le pom.xml ne change pas)
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Code source (et contrats .proto / .xsd) puis construction du JAR
# Les tests sont exécutés séparément (mvn verify) avant la construction de l'image
COPY src ./src
RUN mvn -B -q clean package -DskipTests && cp target/*.jar app.jar

# Jar Spring Boot découpé en couches (US-044) : dépendances, loader, snapshots, code applicatif
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted  && mkdir -p extracted/dependencies extracted/spring-boot-loader extracted/snapshot-dependencies extracted/application


# Étape 2 : image d'exécution minimale (JRE 17 sur Alpine, US-044)
FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Utilisateur non root et dossier de données (volume Docker)
RUN addgroup -S app && adduser -S -G app -H app && mkdir -p /data && chown app:app /data

# Une couche Docker par couche Spring Boot, de la plus stable à la plus changeante :
# une modification du code ne reconstruit et ne retransfère que la dernière (quelques centaines de Ko).
# Fichiers laissés à root (lecture seule pour l'utilisateur app).
COPY --from=build /app/extracted/dependencies/ ./
COPY --from=build /app/extracted/spring-boot-loader/ ./
COPY --from=build /app/extracted/snapshot-dependencies/ ./
COPY --from=build /app/extracted/application/ ./

USER app

EXPOSE 9092 8085

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
