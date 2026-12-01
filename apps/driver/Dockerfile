# syntax=docker/dockerfile:1.7
# PWA do motorista: build com Node, servida por nginx sem root (porta 8080, UID 101).

FROM node:22-alpine AS build
WORKDIR /app
ARG SKIP_TESTS=true
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
RUN if [ "$SKIP_TESTS" != "true" ]; then npm test; fi && npm run build

FROM nginxinc/nginx-unprivileged:1.30-alpine
LABEL org.opencontainers.image.title="boleia-driver" \
      org.opencontainers.image.description="PWA do motorista do Boleia" \
      org.opencontainers.image.licenses="AGPL-3.0-only" \
      org.opencontainers.image.source="https://github.com/cbarauna/boleia-core"
# NGINX_ENTRYPOINT_LOCAL_RESOLVERS: a imagem preenche NGINX_LOCAL_RESOLVERS com o DNS do container.
# PROOFS_ORIGIN: endereço do bucket de comprovantes, liberado no CSP (connect-src).
ENV CORE_API_URL=http://core-api:8080 \
    PROOFS_ORIGIN="" \
    NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1
# Os dois são modelos: a imagem troca as variáveis e grava em /etc/nginx/conf.d.
# security-headers.inc não termina em .conf: só entra onde o default.conf inclui.
COPY nginx/security-headers.inc.template /etc/nginx/templates/security-headers.inc.template
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html/motorista
EXPOSE 8080

# Em Kubernetes, use o nome completo do Service (o resolver do nginx não aplica os domínios de busca):
#   CORE_API_URL=http://core-api.boleia.svc.cluster.local
