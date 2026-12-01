# ADR-003: RabbitMQ como fila com exchange topic, retry e DLQ

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

O core público precisa emitir eventos de domínio para o `notification-worker` e para futuros módulos pagos (WhatsApp, webhooks, painel de atrasos), sem acoplamento direto por chamadas síncronas.

## Decisão

Usar **RabbitMQ** com uma exchange do tipo *topic* (`boleia.events`), filas dedicadas por consumidor (ex.: `notification-worker.entregas` ligada a `entrega.concluida.*`), filas de *retry* com TTL e *Dead Letter Queue* (`<fila>.dlq`), mensagens persistentes e confirmação manual (*ack*).

## Alternativas consideradas

- **Apache Kafka:** excelente para alto volume e replay, mas pesado em memória e operação para uma VPS pequena no MVP.
- **Polling direto no banco:** acopla consumidores ao schema interno do core.

## Consequências

- **Positivas:** leve para rodar em Docker na VPS, suporte maduro no Quarkus (SmallRye Reactive Messaging) e em Go, e roteamento flexível por versão de evento (`*.v1`).
- **Negativas:** sem retenção longa como no Kafka; mensagens falhas após N tentativas exigem inspeção manual na DLQ.
