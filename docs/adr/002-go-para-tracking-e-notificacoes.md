# ADR-002: Go para ingestão de posições e notificações

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

O sistema possui dois fluxos com perfil diferente do domínio transacional:
1. `tracking-service`: alta frequência de escrita (lotes de posições GPS), validação leve e consulta rápida da última posição.
2. `notification-worker`: consumidor assíncrono de eventos para disparo de e-mails (e futuramente WhatsApp/SMS).

## Decisão

Implementar `tracking-service` e `notification-worker` em **Go**, como binários independentes e enxutos.

## Alternativas consideradas

- **Manter tudo dentro do `core-api`:** simplificaria o deploy inicial, mas acoplaria a carga de telemetria ao pool de conexões e à memória do domínio transacional.

## Consequências

- **Positivas:** consumo mínimo de RAM/CPU, inicialização instantânea, concorrência simples e isolamento da carga de GPS (evitando o gargalo de crescimento do banco transacional relatado pelo Fleetbase).
- **Negativas:** duas linguagens no backend e necessidade de manter contratos explícitos entre core e serviços Go. Se o prazo do MVP apertar, o `notification-worker` pode começar dentro do core e ser extraído depois.
