# ADR-008: Posições GPS em schema próprio com TimescaleDB

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

Dados de telemetria crescem muito mais rápido que dados cadastrais e transacionais. Misturá-los sem isolamento degrada backups, índices e espaço em disco do banco principal.

## Decisão

Manter um único PostgreSQL no MVP com **dois schemas isolados** (`core` para o `core-api` com usuário `core_app`, e `tracking` para o `tracking-service` com usuário `tracking_app`). As posições ficam em `tracking.positions` como *hypertable* do **TimescaleDB** com compressão e política de retenção de 90 dias (LGPD), além de `tracking.last_positions` atualizada por *upsert*.

## Plano B

Caso o ambiente de produção migre para um Postgres gerenciado sem suporte ao TimescaleDB (ou por restrição de licença das features de compressão/retenção), substituir a *hypertable* por **particionamento nativo mensal do PostgreSQL** com job de remoção de partições antigas.

## Consequências

- **Positivas:** isolamento de permissões e carga desde o dia 1; separação física futura exige apenas trocar a string de conexão do `tracking-service`.
- **Negativas:** dependência da imagem TimescaleDB em self-host (VPS).
