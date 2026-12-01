# ADR-012: Contrato e versionamento dos eventos de domínio

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

Como o `notification-worker` e os futuros módulos pagos dependem dos eventos publicados no RabbitMQ, mudanças incompatíveis no payload quebrariam consumidores independentes.

## Decisão

Tratar os eventos como **API pública do open core** (documentados em `docs/eventos.md`), seguindo envelope inspirado no CloudEvents (`id`, `type`, `version`, `company_id`, `occurred_at`, `data`) e routing key versionada (`<entidade>.<acao>.v<N>`, ex.: `entrega.concluida.v1`).

## Regras de evolução

- Adicionar campo opcional em `data` é retrocompatível e mantém a versão atual.
- Remover campo ou alterar seu significado exige nova versão (`v2`), publicada em paralelo à `v1` durante a janela de migração.

## Consequências

- **Positivas:** desacopla ciclos de deploy entre `core-api`, `notification-worker` e extensões privadas.
- **Negativas:** exige disciplina de versionamento e suporte temporário a duas versões durante eventuais quebras de contrato.
