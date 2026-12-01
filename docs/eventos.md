# Contrato de eventos: Boleia

Os eventos de domínio publicados pelo `boleia-core` formam uma **API pública** para workers internos e módulos externos (como notificações por WhatsApp, webhooks e painel de atrasos). Qualquer alteração segue as regras de versionamento do [ADR-012](adr/012-contrato-e-versionamento-de-eventos.md).

## Transporte e topologia

- **Exchange:** `boleia.events` (tipo `topic`, *durable*)
- **Routing key:** `<entidade>.<acao>.v<N>` (ex.: `entrega.concluida.v1`)
- **Entrega:** *at-least-once* (via padrão *outbox* em `core.outbox_events`, [ADR-004](adr/004-outbox-com-skip-locked.md))
- **Consumidores:** cada serviço cria sua própria fila ligada às routing keys de interesse, com fila de *retry* (TTL) e *Dead Letter Queue* (`<fila>.dlq`), mantendo idempotência pelo `id` do evento ([ADR-003](adr/003-rabbitmq-como-fila.md)).

## Envelope padrão

```json
{
  "id": "0193f1c2-7b4a-7000-8000-000000000001",
  "type": "entrega.concluida",
  "version": 1,
  "company_id": "0193f1b0-0000-7000-8000-000000000001",
  "occurred_at": "2026-11-27T14:03:00Z",
  "data": {}
}
```

| Campo | Tipo | Descrição |
|---|---|---|
| `id` | UUID v7 | Identificador único do evento (chave de idempotência para consumidores) |
| `type` | string | Nome do evento sem o sufixo de versão |
| `version` | integer | Versão do contrato do campo `data` |
| `company_id` | UUID | Empresa dona do registro (isolamento multi-tenant) |
| `occurred_at` | RFC 3339 (UTC) | Momento em que o fato ocorreu (no aparelho do motorista, quando aplicável) |
| `data` | object | Carga específica do evento |

## Regras de versionamento

1. Adicionar um campo **opcional** em `data` é retrocompatível e mantém a versão atual.
2. Remover um campo, torná-lo obrigatório ou mudar seu significado cria uma **nova versão** (`v2`), publicada em paralelo à `v1` durante a janela de migração.

---

## Catálogo de eventos (MVP)

### 1. `entrega.criada.v1`

Publicado pelo `core-api` quando uma entrega é cadastrada.

```json
{
  "id": "0193f1c2-...",
  "type": "entrega.criada",
  "version": 1,
  "company_id": "0193f1b0-...",
  "occurred_at": "2026-11-27T10:15:00Z",
  "data": {
    "shipment_id": "0193f1c1-...",
    "customer_id": "0193f1a1-...",
    "tracking_code": "BOL-9K4M2P7X",
    "expected_delivery_at": "2026-11-28T18:00:00Z"
  }
}
```

### 2. `entrega.status_alterado.v1`

Publicado pelo `core-api` em qualquer transição válida de status da entrega (`criada`, `coletada`, `em rota`, `entregue`, `ocorrência` ou reabertura pelo operador).

```json
{
  "id": "0193f1c3-...",
  "type": "entrega.status_alterado",
  "version": 1,
  "company_id": "0193f1b0-...",
  "occurred_at": "2026-11-27T12:30:00Z",
  "data": {
    "shipment_id": "0193f1c1-...",
    "trip_id": "0193f1c0-...",
    "previous_status": "coletada",
    "new_status": "em_rota",
    "source": "motorista",
    "reason": null
  }
}
```

### 3. `entrega.concluida.v1`

Publicado pelo `core-api` quando a entrega recebe baixa como `entregue` com comprovante. Consumido pelo `notification-worker` no MVP para enviar o e-mail ao embarcador.

```json
{
  "id": "0193f1c4-...",
  "type": "entrega.concluida",
  "version": 1,
  "company_id": "0193f1b0-...",
  "occurred_at": "2026-11-27T14:03:00Z",
  "data": {
    "shipment_id": "0193f1c1-...",
    "customer_id": "0193f1a1-...",
    "trip_id": "0193f1c0-...",
    "tracking_code": "BOL-9K4M2P7X",
    "proof_id": "0193f1c4-aaaa-...",
    "recipient_name": "Maria Silva"
  }
}
```

### 4. `viagem.iniciada.v1`

Publicado pelo `core-api` quando a viagem passa de `planejada` para `em_andamento`.

```json
{
  "id": "0193f1c5-...",
  "type": "viagem.iniciada",
  "version": 1,
  "company_id": "0193f1b0-...",
  "occurred_at": "2026-11-27T08:00:00Z",
  "data": {
    "trip_id": "0193f1c0-...",
    "driver_id": "0193f1b2-...",
    "vehicle_id": "0193f1b3-...",
    "stops_count": 6
  }
}
```

### 5. `viagem.finalizada.v1`

Publicado pelo `core-api` quando todas as entregas da viagem estão em `entregue` ou `ocorrência` e a viagem passa para `finalizada`.

```json
{
  "id": "0193f1c6-...",
  "type": "viagem.finalizada",
  "version": 1,
  "company_id": "0193f1b0-...",
  "occurred_at": "2026-11-27T17:45:00Z",
  "data": {
    "trip_id": "0193f1c0-...",
    "driver_id": "0193f1b2-...",
    "delivered_count": 5,
    "occurrence_count": 1
  }
}
```

### 6. `posicao.recebida.v1`

Publicado pelo `tracking-service` de forma **amostrada** (no máximo um evento por motorista a cada poucos minutos). Sem consumidores no MVP; reservado para extensões futuras como cercas eletrônicas (*geofences*).

```json
{
  "id": "0193f1c7-...",
  "type": "posicao.recebida",
  "version": 1,
  "company_id": "0193f1b0-...",
  "occurred_at": "2026-11-27T13:10:00Z",
  "data": {
    "driver_id": "0193f1b2-...",
    "trip_id": "0193f1c0-...",
    "lat": -12.9714,
    "lng": -38.5014,
    "accuracy_meters": 18.5,
    "source": "acao"
  }
}
```
