# ADR-004: Padrão outbox com SKIP LOCKED

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

Atualizar o estado de uma entrega no banco e publicar um evento no RabbitMQ são operações em sistemas distintos. Sem coordenação, uma falha parcial pode salvar a entrega sem emitir o evento (ou emitir evento de uma transação que sofreu rollback).

## Decisão

Gravar a mudança de domínio e o registro em `core.outbox_events` **na mesma transação** do PostgreSQL. Um job `@Scheduled` dentro do `core-api` lê lotes pendentes com `FOR UPDATE SKIP LOCKED`, publica no RabbitMQ com *publisher confirms* e marca `publicado_em`. Eventos publicados há mais de 7 dias são removidos por limpeza periódica.

## Alternativas consideradas

- **Debezium (CDC):** evita polling, mas adiciona infraestrutura extra (Kafka Connect/Debezium) desnecessária no MVP.
- **Publicação direta após commit:** vulnerável a perda silenciosa de eventos em quedas de processo ou rede.

## Consequências

- **Positivas:** consistência garantida entre banco e mensageria, seguro para múltiplas instâncias do `core-api` graças ao `SKIP LOCKED`.
- **Negativas:** garantia de entrega *at-least-once* (pelo menos uma vez), exigindo que consumidores sejam idempotentes (via `processed_events`).
