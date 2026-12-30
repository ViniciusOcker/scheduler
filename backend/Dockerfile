# Estágio 1: Build com Maven + JDK 25
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /app

COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src ./src
RUN ./mvnw clean package -DskipTests -B

# Estágio 2: Runtime enxuto com JRE 25
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring

COPY --from=build /app/target/*.jar app.jar
COPY scripts/scheduler-cli.sh /app/scheduler-cli.sh
RUN chmod +x /app/scheduler-cli.sh

# Diretorio de logs estruturados (LOG_DIR no infra-stab): o volume nomeado
# herda esta propriedade na primeira montagem, permitindo que o usuario
# nao-root `spring` grave os JSONs coletados pelo Promtail.
RUN mkdir -p /var/log/scheduler && chown spring:spring /var/log/scheduler

USER spring:spring

ENV SPRING_PROFILES_ACTIVE=docker

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]