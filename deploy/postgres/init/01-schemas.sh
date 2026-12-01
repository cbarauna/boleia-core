#!/bin/bash
# Roda só na primeira vez que o volume do Postgres é criado.
# Cria um schema e um usuário por serviço (ver ADR-008 em docs/arquitetura.md):
#   core      -> usado só pelo core-api      (usuário core_app)
#   tracking  -> usado só pelo tracking-service (usuário tracking_app)
# Nenhum serviço enxerga o schema do outro.
set -euo pipefail

psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" \
  --dbname "$POSTGRES_DB" \
  -v core_password="$CORE_DB_PASSWORD" \
  -v tracking_password="$TRACKING_DB_PASSWORD" <<'SQL'
CREATE EXTENSION IF NOT EXISTS timescaledb;

-- Ninguém cria objetos no schema public.
REVOKE ALL ON SCHEMA public FROM PUBLIC;

CREATE ROLE core_app LOGIN PASSWORD :'core_password';
CREATE ROLE tracking_app LOGIN PASSWORD :'tracking_password';

CREATE SCHEMA core AUTHORIZATION core_app;
CREATE SCHEMA tracking AUTHORIZATION tracking_app;

REVOKE ALL ON SCHEMA core FROM PUBLIC;
REVOKE ALL ON SCHEMA tracking FROM PUBLIC;

ALTER ROLE core_app SET search_path = core;
ALTER ROLE tracking_app SET search_path = tracking, public;

-- As funções do TimescaleDB ficam no schema public: o tracking precisa usá-las.
GRANT USAGE ON SCHEMA public TO tracking_app;
SQL
