# Boleia

[![core-api](https://github.com/cbarauna/boleia-core/actions/workflows/core-api.yml/badge.svg)](https://github.com/cbarauna/boleia-core/actions/workflows/core-api.yml)
[![driver](https://github.com/cbarauna/boleia-core/actions/workflows/driver.yml/badge.svg)](https://github.com/cbarauna/boleia-core/actions/workflows/driver.yml)
[![infra](https://github.com/cbarauna/boleia-core/actions/workflows/infra.yml/badge.svg)](https://github.com/cbarauna/boleia-core/actions/workflows/infra.yml)
[![Licença: AGPL-3.0](https://img.shields.io/badge/licen%C3%A7a-AGPL--3.0-blue.svg)](LICENSE)

**Ajuda pequenas transportadoras a acompanhar cada entrega do embarque ao canhoto assinado, sem depender de ligação para o motorista nem de planilha.**

> 🚧 Em construção. Este é o núcleo *open source* do Boleia. Acompanhe o progresso pelos commits e pelas [decisões técnicas](docs/adr/).

## Demonstração

_Em breve: link da aplicação no ar, login de teste e GIF do fluxo completo._

## O problema

Em transportadoras pequenas, o acompanhamento das entregas acontece por WhatsApp e planilha:

- o cliente pergunta "cadê minha carga?" e o operador precisa ligar para o motorista;
- o canhoto de papel volta dias depois, ou se perde, e o faturamento atrasa;
- não existe um histórico confiável do que aconteceu com cada entrega.

## Funcionalidades (MVP)

- [ ] Cadastro de embarcadores, destinatários e endereços por CEP
- [ ] Entregas com prazo previsto e histórico de status
- [ ] Viagens (romaneio) com paradas de coleta e entrega
- [ ] Página do motorista por link, sem criar conta, funcionando offline
- [x] Canhoto digital: foto e assinatura
- [ ] Página pública de rastreio por código
- [ ] E-mail ao embarcador com o comprovante
- [ ] Painel do operador com mapa das últimas posições

## Arquitetura

```mermaid
flowchart LR
    OP[Console<br/>Angular] --> CORE[core-api<br/>Quarkus]
    MOT[PWA do motorista<br/>React] --> CORE
    MOT --> TRK[tracking-service<br/>Go]
    CORE -->|outbox| MQ[(RabbitMQ)]
    MQ --> NOTIF[notification-worker<br/>Go]
    CORE --> PG[(PostgreSQL<br/>schema core)]
    TRK --> PG2[(PostgreSQL + TimescaleDB<br/>schema tracking)]
    MOT -->|URL assinada| S3[(S3)]
```

Detalhes, modelo de dados e fluxos em [docs/arquitetura.md](docs/arquitetura.md). O contrato público dos eventos está em [docs/eventos.md](docs/eventos.md).

## Stack

| Tecnologia | Por quê |
|---|---|
| **Quarkus** (Java) | Domínio rico em regras; ecossistema maduro de persistência e segurança; sobe rápido e usa pouca memória |
| **Go** | Ingestão de posições GPS e notificações: alto volume, pouca regra, muitas conexões com pouca memória |
| **RabbitMQ** | Fila leve para o volume do MVP, com retry e fila de erros (DLQ) |
| **PostgreSQL + TimescaleDB** | Um banco, dois schemas isolados; posições GPS em *hypertable* com retenção automática |
| **Angular** | Console administrativo com muitas telas, tabelas e formulários |
| **React (PWA)** | Página do motorista leve, que funciona offline no celular |
| **S3** (SeaweedFS no ambiente local) | Fotos e assinaturas enviadas direto pelo celular, sem passar pela API |

## Desafios e decisões técnicas

Cada decisão importante está registrada em [docs/adr/](docs/adr/) no formato problema → decisão → consequências.

## Como rodar localmente

Pré-requisitos: Docker com Docker Compose v2.

```bash
cd deploy
cp .env.example .env
./gen-jwt-keys.sh        # chaves do login (JWT)
docker compose up -d --wait
./check-infra.sh
```

| Serviço | Endereço |
|---|---|
| PostgreSQL | `localhost:5432` (usuários `core_app` e `tracking_app`) |
| RabbitMQ (painel) | http://localhost:15672 |
| S3 | http://localhost:8333 |
| core-api | http://localhost:8080 (health em `/q/health`, documentação em `/q/swagger-ui`) |
| PWA do motorista | http://localhost:5173/motorista/ (abra pelo link gerado em `POST /v1/trips/{id}/driver-link`) |

Para derrubar tudo e apagar os dados: `docker compose down -v`.

Para testar a API, cadastre uma empresa e use o token devolvido:

```bash
curl -s localhost:8080/v1/auth/signup -H 'Content-Type: application/json' \
  -d '{"companyName":"Minha Transportadora","name":"Ana","email":"ana@exemplo.com.br","password":"uma-senha-forte"}'
curl -s localhost:8080/v1/shipments -H "Authorization: Bearer <accessToken>"
```

O contrato completo está em [docs/api/openapi.yaml](docs/api/openapi.yaml) e navegável em http://localhost:8080/q/swagger-ui.

| Rota | O que faz |
|---|---|
| `POST /v1/auth/signup`, `POST /v1/auth/login` | cadastro da empresa e login |
| `GET /v1/auth/me`, `PUT /v1/auth/password` | usuário logado e troca de senha |
| `/v1/users` | equipe do escritório (só o dono cria; plano grátis: 2 usuários) |
| `/v1/customers` | embarcadores e destinatários, com CPF ou CNPJ (inclusive alfanumérico) |
| `/v1/places` | endereços de coleta e entrega |
| `/v1/shipments` | entregas, que só aceitam cliente e locais da própria empresa |
| `/v1/drivers`, `/v1/vehicles` | motoristas (plano grátis: 5) e veículos (placa antiga ou Mercosul) |
| `/v1/trips` | viagens (romaneios): motorista, data, paradas de coleta e entrega em ordem |
| `POST /v1/trips/{id}/driver-link` | link do motorista, enviado por WhatsApp; `DELETE` revoga |
| `/v1/driver/session`, `/v1/driver/trip` | PWA do motorista: troca o código do link por um token de 15 minutos e mostra as paradas |
| `POST /v1/driver/actions` | ações do motorista (chegou, coletou ou entregou, ocorrência), com `Idempotency-Key` |
| `POST /v1/driver/proofs` | foto do canhoto ou assinatura: URL assinada para enviar direto ao bucket; depois `/proofs/{id}/complete` |
| `GET /v1/shipments/{id}/proofs` | comprovantes da entrega para o escritório, com links de 5 minutos |

### Kubernetes

Os manifestos do core-api ficam em `deploy/k8s` (Kustomize), com um overlay `local` e um `producao`. Veja [deploy/k8s/README.md](deploy/k8s/README.md).

## Estrutura

```
apps/core-api             Quarkus: domínio, regras e API
apps/console              Angular: painel do operador
apps/driver               React PWA: motorista e rastreio público
services/tracking-service Go: posições GPS
services/notification-worker Go: notificações
deploy/                   Docker Compose, manifestos Kubernetes, scripts e dados de demonstração
docs/                     arquitetura, ADRs e contrato de eventos
```

## Próximos passos

- [x] Infraestrutura local e CI
- [x] core-api: empresas, login, cadastros e entregas
- [x] Viagens e link do motorista
- [x] PWA do motorista com fila offline
- [x] Foto do canhoto e assinatura (upload direto ao S3)
- [ ] tracking-service e mapa
- [ ] Outbox e notificações
- [ ] Rastreio público
- [ ] Deploy e dados de demonstração

## Licença

O núcleo do Boleia é licenciado sob a [GNU AGPL-3.0](LICENSE): uso livre, inclusive comercial e em servidor próprio. Quem oferecer uma versão modificada como serviço na rede precisa publicar as modificações sob a mesma licença.

Módulos avançados e a versão hospedada são oferecidos separadamente, e há licença comercial para quem precisar usar o core sem as obrigações da AGPL. Motivos da escolha em [ADR-010](docs/adr/010-licenca-agpl-3-no-core.md).

No momento, o projeto não aceita contribuições de código. Veja [CONTRIBUTING.md](CONTRIBUTING.md).
