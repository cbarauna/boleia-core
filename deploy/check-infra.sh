#!/bin/bash
# Verifica se a infraestrutura local subiu do jeito esperado.
# Uso (na pasta deploy/, com o compose no ar): ./check-infra.sh
# Também roda no CI.
set -euo pipefail

cd "$(dirname "$0")"
set -a; source .env; set +a

ok()   { printf '  \033[32m✔\033[0m %s\n' "$1"; }
fail() { printf '  \033[31m✘\033[0m %s\n' "$1"; exit 1; }

as_user() { # as_user <usuário> <senha> <sql>
  docker compose exec -T -e PGPASSWORD="$2" postgres \
    psql -h localhost -U "$1" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 -qtAc "$3"
}

echo "PostgreSQL"
as_user core_app "$CORE_DB_PASSWORD" "SELECT 1" >/dev/null && ok "core_app conecta"
as_user tracking_app "$TRACKING_DB_PASSWORD" "SELECT 1" >/dev/null && ok "tracking_app conecta"

as_user core_app "$CORE_DB_PASSWORD" \
  "CREATE TABLE core._check (id int); DROP TABLE core._check;" \
  && ok "core_app cria tabelas no schema core"

if as_user core_app "$CORE_DB_PASSWORD" "CREATE TABLE tracking._check (id int);" 2>/dev/null; then
  fail "core_app NÃO deveria acessar o schema tracking"
else
  ok "core_app não acessa o schema tracking"
fi

if as_user tracking_app "$TRACKING_DB_PASSWORD" "CREATE TABLE core._check (id int);" 2>/dev/null; then
  fail "tracking_app NÃO deveria acessar o schema core"
else
  ok "tracking_app não acessa o schema core"
fi

as_user tracking_app "$TRACKING_DB_PASSWORD" "
  CREATE TABLE tracking._check (ts timestamptz NOT NULL, v int);
  SELECT create_hypertable('tracking._check', by_range('ts'));
  DROP TABLE tracking._check;" >/dev/null \
  && ok "tracking_app cria hypertable do TimescaleDB"

echo "RabbitMQ"
docker compose exec -T rabbitmq rabbitmq-diagnostics -q ping >/dev/null && ok "responde ao ping"

echo "S3 (SeaweedFS)"
docker compose run --rm -T --no-deps --entrypoint aws s3-setup s3api head-bucket --endpoint-url http://s3:8333 --bucket "$PROOFS_BUCKET" >/dev/null \
  2>&1 || fail "bucket ${PROOFS_BUCKET} não existe"
ok "bucket ${PROOFS_BUCKET} existe"
# A PWA envia as fotos direto ao bucket (ADR-019): o CORS libera só a origem da PWA.
s3="http://localhost:${S3_PORT:-8333}/${PROOFS_BUCKET}/check.jpg"
preflight() { curl -s -o /dev/null -D - -X OPTIONS "$s3" -H "Origin: $1" -H 'Access-Control-Request-Method: PUT' \
  -H 'Access-Control-Request-Headers: content-type' | tr -d '\r' | grep -i '^access-control-allow-origin:' || true; }
[ -n "$(preflight "http://localhost:${DRIVER_PORT:-5173}")" ] || fail "CORS do bucket não libera a PWA do motorista"
ok "CORS libera o envio a partir da PWA"
[ -z "$(preflight "https://outro-site.exemplo")" ] || fail "CORS do bucket libera qualquer origem"
ok "CORS recusa outras origens"
anon=$(curl -s -o /dev/null -w '%{http_code}' -X PUT --data 'x' "$s3")
[ "$anon" = "403" ] || fail "bucket aceitou envio sem assinatura (HTTP $anon)"
ok "bucket privado: recusa envio sem URL assinada"

echo "core-api"
docker compose exec -T core-api wget -q -O /dev/null http://127.0.0.1:8080/q/health/ready \
  || fail "core-api não está pronto (/q/health/ready)"
ok "pronto, com banco conectado e migrações aplicadas"

# Fluxo de login de ponta a ponta: cadastro devolve token, rota protegida aceita o token e recusa sem ele.
api() { docker compose exec -T core-api wget -q -O - "$@" 2>/dev/null; }
email="check-$(date +%s)-$$@exemplo.com.br"
token=$(api --header 'Content-Type: application/json' \
  --post-data "{\"companyName\":\"Check Infra\",\"name\":\"Check\",\"email\":\"$email\",\"password\":\"senha-do-check-123\"}" \
  http://127.0.0.1:8080/v1/auth/signup | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p' || true)
[ -n "$token" ] || fail "cadastro não devolveu token (chaves JWT configuradas?)"
ok "cadastro de empresa devolve token"
api --header "Authorization: Bearer $token" http://127.0.0.1:8080/v1/shipments >/dev/null \
  || fail "rota protegida recusou um token válido"
ok "rota protegida aceita o token"
if api http://127.0.0.1:8080/v1/shipments >/dev/null; then fail "rota protegida aceitou requisição sem token"; fi
ok "rota protegida recusa requisição sem token"

echo "driver (PWA do motorista)"
docker compose exec -T driver wget -q -O /dev/null http://127.0.0.1:8080/motorista/ \
  || fail "PWA do motorista não responde em /motorista/"
ok "serve a PWA em /motorista/"
status=$(docker compose exec -T driver sh -c 'wget -S -q -O /dev/null http://127.0.0.1:8080/v1/driver/trip 2>&1 | grep -m1 "HTTP/" | cut -d" " -f4')
[ "$status" = "401" ] || fail "o nginx não repassa /v1 ao core-api (esperado 401 sem token, veio $status)"
ok "repassa /v1 ao core-api"

echo "Tudo certo."
