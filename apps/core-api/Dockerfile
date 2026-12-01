# syntax=docker/dockerfile:1.7
#
# Imagem do core-api pronta para Docker e Kubernetes.
#
# Build (na pasta apps/core-api):
#   docker build -t boleia/core-api .
#   docker build --build-arg SKIP_TESTS=false -t boleia/core-api .   # roda os testes no build
#
# Configuração só por variáveis de ambiente (ver "Executando" no fim do arquivo).

############################
# 1. Build
############################
FROM maven:3.9.11-eclipse-temurin-21-alpine AS build
WORKDIR /workspace

ARG SKIP_TESTS=true

# Dependências primeiro: esta camada só é refeita quando o pom.xml muda.
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B package -DskipTests=${SKIP_TESTS}

############################
# 2. Runtime
############################
FROM eclipse-temurin:21-jre-alpine

LABEL org.opencontainers.image.title="boleia-core-api" \
      org.opencontainers.image.description="Núcleo do Boleia: entregas, viagens e regras de negócio" \
      org.opencontainers.image.licenses="AGPL-3.0-only" \
      org.opencontainers.image.source="https://github.com/cbarauna/boleia-core"

# Usuário sem privilégios com UID numérico: o Kubernetes só aceita
# runAsNonRoot quando a imagem declara um UID numérico.
ARG APP_UID=10001
RUN addgroup -S -g ${APP_UID} boleia \
 && adduser -S -D -H -u ${APP_UID} -G boleia boleia

WORKDIR /app

# Layout fast-jar do Quarkus, da camada que muda menos para a que muda mais.
COPY --from=build --chown=${APP_UID}:${APP_UID} /workspace/target/quarkus-app/lib/ /app/lib/
COPY --from=build --chown=${APP_UID}:${APP_UID} /workspace/target/quarkus-app/quarkus/ /app/quarkus/
COPY --from=build --chown=${APP_UID}:${APP_UID} /workspace/target/quarkus-app/*.jar /app/
COPY --from=build --chown=${APP_UID}:${APP_UID} /workspace/target/quarkus-app/app/ /app/app/

USER ${APP_UID}:${APP_UID}
EXPOSE 8080

# A JVM respeita o limite de memória do contêiner/pod.
# Para ajustar sem rebuild: defina JAVA_OPTS_APPEND no deploy.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom" \
    JAVA_OPTS_APPEND=""

# "exec" deixa a JVM como PID 1: ela recebe o SIGTERM do Docker/Kubernetes
# e faz o desligamento gracioso (quarkus.shutdown.timeout).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS $JAVA_OPTS_APPEND -jar /app/quarkus-run.jar"]

# Executando:
#   docker run -p 8080:8080 \
#     -e POSTGRES_HOST=... -e POSTGRES_DB=boleia \
#     -e CORE_DB_USER=core_app -e CORE_DB_PASSWORD=... \
#     boleia/core-api
#
# Health checks (Kubernetes):
#   liveness:  GET /q/health/live
#   readiness: GET /q/health/ready   (inclui o banco de dados)
#   startup:   GET /q/health/started
