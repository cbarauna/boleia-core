# Arquitetura do MVP: Boleia

> Status: proposta. Cada decisão marcada com **ADR** vira um registro em `docs/adr/` quando for confirmada.

## Visão geral

```mermaid
flowchart LR
    subgraph Usuarios
        OP[Operador / Dono<br/>console web]
        MOT[Motorista<br/>PWA por link]
        CLI[Embarcador / Destinatário<br/>página de rastreio]
    end

    subgraph Boleia
        CORE[core-api<br/>Quarkus]
        TRK[tracking-service<br/>Go]
        NOTIF[notification-worker<br/>Go]
        MQ[(RabbitMQ)]
        PG[(PostgreSQL<br/>+ TimescaleDB)]
        S3[(Armazenamento S3<br/>fotos e assinaturas)]
    end

    OP -->|REST| CORE
    OP -->|últimas posições| TRK
    CLI -->|REST público| CORE
    MOT -->|baixas, ocorrências| CORE
    MOT -->|posições GPS em lote| TRK
    MOT -->|upload direto por URL assinada| S3

    CORE -->|schema core| PG
    CORE -->|eventos de domínio via outbox| MQ
    TRK -->|schema tracking| PG
    MQ --> NOTIF
    NOTIF -->|e-mail| EXT[Provedor de e-mail]
```

## Componentes

### core-api (Quarkus)

Dono de todo o domínio: empresas, usuários, cadastros, entregas, viagens, status, comprovantes e regras de negócio.

- REST com Quarkus REST, Hibernate ORM com Panache, Hibernate Validator.
- Publica eventos de domínio na fila usando o **padrão outbox** (ver abaixo).
- **Não consome posições GPS.** O volume de GPS fica todo no `tracking-service`, e o console busca as últimas posições direto nele.
- **Por que Quarkus** (ADR-001): domínio rico em regras e validações, ecossistema Java maduro para persistência e segurança, tempo de subida e memória baixos para rodar barato, e é a stack principal do autor.

### tracking-service (Go)

Recebe posições GPS dos motoristas e grava na tabela de séries temporais.

- Endpoint `POST /v1/positions` aceita **lote** de posições (com o horário original de cada uma, pensando no modo offline).
- Valida o token de acesso curto do motorista com a chave pública (não precisa chamar o core; ver "Segurança").
- Grava em `tracking.positions` (hypertable TimescaleDB) e mantém `tracking.last_positions` (uma linha por motorista, atualizada por *upsert*).
- Endpoint `GET /v1/last-positions` para o mapa do console, autenticado com o token do escritório e filtrado por `company_id`.
- Publica `posicao.recebida` apenas de forma **amostrada** (no máximo uma por motorista a cada poucos minutos), para consumidores futuros como cercas eletrônicas. Nenhum consumidor no MVP.
- **Dono exclusivo do schema `tracking`**, com um usuário de banco que só tem permissão nesse schema. O core nunca lê esse schema direto (ADR-008).

#### Limitação do GPS pela web (importante)

Navegadores pausam a geolocalização quando a tela bloqueia ou a página vai para segundo plano, e no iOS a restrição é maior.
Por isso, no MVP, **a posição é registrada nas ações do motorista** (abrir a página, iniciar parada, dar baixa, registrar ocorrência) e enquanto a página estiver aberta em primeiro plano. **Não é rastreio contínuo.**

Rastreio contínuo em segundo plano exige app nativo. O caminho natural é um **app do motorista em Flutter** (stack que o autor já domina), na v2 ou no plano pago, usando a mesma API.
- **Por que Go** (ADR-002): é o caminho de maior volume e menor regra de negócio. Muitas conexões simultâneas, pouca memória, binário pequeno, e isola a carga de GPS do banco transacional. É exatamente o problema que o Fleetbase relata (log do MySQL passando de 300 GB por causa da telemetria).

### notification-worker (Go)

Consome eventos e envia notificações.

- MVP: e-mail ao embarcador quando a entrega é concluída, com link do comprovante.
- Depois (pago): WhatsApp e SMS. Como o worker é separado, o módulo pago só adiciona novos canais.
- Garante **no máximo um envio por evento**, guardando os IDs de eventos já processados na tabela `processed_events` no mesmo PostgreSQL (sem precisar de outro banco).

### Front-ends

| App | Tecnologia | Por quê |
|---|---|---|
| **console** (operador e dono) | Angular | Telas de cadastro, tabelas e formulários: Angular brilha em aplicações administrativas grandes e tipadas |
| **driver** (motorista) e **tracking** (rastreio público) | React como PWA | Precisa ser leve, abrir rápido em celular simples e funcionar offline (service worker + IndexedDB) |

> Alternativa a considerar: fazer tudo em Angular para reduzir a quantidade de tecnologias. A divisão acima mostra as duas stacks do autor, mas a justificativa precisa estar no README.

### Infraestrutura

| Peça | Escolha | Por quê |
|---|---|---|
| Fila | **RabbitMQ** (ADR-003) | Mais leve que Kafka para o volume do MVP, conector pronto no Quarkus (SmallRye Reactive Messaging) e cliente oficial em Go, com plano gratuito gerenciado disponível |
| Banco | **PostgreSQL + TimescaleDB** (ADR-008) | Um único Postgres no MVP, com dois schemas: `core` (core-api) e `tracking` (tracking-service), cada um com seu usuário de banco. Posições numa hypertable com compressão e retenção automática. Separar em outro servidor depois é trocar a conexão do tracking-service |
| Fotos e assinaturas | **S3 compatível** (SeaweedFS local, Cloudflare R2 ou similar em produção; o MinIO deixou de publicar imagens Docker) (ADR-009) | O motorista envia direto para o armazenamento por URL assinada, sem passar arquivo pela API |
| Mapas | Leaflet + OpenStreetMap | Gratuito; respeitar a política de uso dos tiles |
| CEP | ViaCEP | Gratuito, sem chave |

#### Atenções do TimescaleDB (ADR-008)

- Muitos Postgres gerenciados não oferecem a extensão, e compressão e retenção ficam sob a licença própria da Timescale (uso livre em self-host). Isso combina com o deploy em VPS.
- **Plano B:** particionamento nativo do Postgres por mês na tabela de posições, com remoção das partições antigas por job. Funciona em qualquer Postgres gerenciado.

#### Topologia do RabbitMQ (ADR-003)

- Uma exchange do tipo *topic*: `boleia.events`. A routing key é o tipo do evento (ex.: `entrega.concluida.v1`).
- Cada consumidor tem a **própria fila** ligada às chaves que interessam (ex.: `notification-worker.entregas` ← `entrega.concluida.*`).
- **Novas tentativas com espera** (fila de retry com TTL) e, depois de N falhas, a mensagem vai para a **DLQ** do consumidor (`<fila>.dlq`), para análise.
- Mensagens persistentes e filas *durable*; confirmação manual (*ack*) só depois de processar.

## Modelo de dados (MVP)

```mermaid
erDiagram
    companies ||--o{ users : tem
    companies ||--o{ customers : atende
    companies ||--o{ drivers : tem
    companies ||--o{ vehicles : tem
    customers ||--o{ shipments : contrata
    places ||--o{ shipments : "origem / destino"
    shipments ||--o{ shipment_events : historico
    shipments ||--o{ proofs : comprovantes
    trip_stops ||--o{ proofs : registra
    trips ||--o{ trip_stops : paradas
    shipments ||--o{ trip_stops : "aparece em"
    drivers ||--o{ trips : dirige
    vehicles ||--o{ trips : usado
    drivers ||--o{ positions : envia
```

| Tabela | Campos principais |
|---|---|
| `companies` | id, nome, cnpj, plano |
| `users` | id, company_id, nome, e-mail, hash da senha, papel (dono, operador) |
| `customers` | id, company_id, razão social, cnpj/cpf, e-mail para notificação |
| `places` | id, company_id, cep, logradouro, número, cidade, uf, lat, lng |
| `drivers` | id, company_id, nome, celular, tipo (próprio, agregado) |
| `vehicles` | id, company_id, placa, tipo |
| `shipments` (entrega) | id, company_id, customer_id, origem, destino, código de rastreio, **prazo previsto**, status, volumes, peso, nº da nota fiscal (texto livre no MVP) |
| `shipment_events` | id, company_id, shipment_id, status anterior e novo, origem (operador, motorista, sistema), autor, ocorrido_em, recebido_em, observação |
| `trips` (viagem / romaneio) | id, company_id, driver_id, vehicle_id, status, data planejada |
| `trip_stops` | id, company_id, trip_id, shipment_id, **tipo (coleta, entrega)**, ordem, status |
| `proofs` | id, company_id, shipment_id, trip_stop_id, tipo (entrega, ocorrência), chave da foto, chave da assinatura, nome e documento de quem recebeu, lat/lng, horário |
| `tracking.positions` | company_id, driver_id, trip_id, lat, lng, precisão, origem (ação, página aberta), horário no aparelho, horário recebido (hypertable) |
| `tracking.last_positions` | company_id, driver_id, trip_id, lat, lng, horário (uma linha por motorista) |
| `driver_actions` | id da ação (UUID gerado no aparelho), company_id, driver_id, resultado: base da idempotência |
| `driver_access_links` | id, company_id, trip_id, hash do código do link, expira_em, revogado_em |
| `outbox_events` | id, tipo, versão, company_id, payload, criado_em, publicado_em |
| `processed_events` | event_id, consumer, processado_em |

Toda tabela de negócio tem `company_id` explícito (inclusive filhas e a *hypertable* `positions`), garantindo compatibilidade direta com `@TenantId` do Hibernate e consultas de retenção sem *joins* extras.

As tabelas sem prefixo ficam no schema `core`.

### Proposta para a questão da coleta

**A coleta é uma parada da viagem** (`trip_stops.tipo = coleta`), não uma viagem própria. Isso resolve os dois casos com o mesmo modelo:

- **Lotação:** uma viagem com uma parada de coleta e uma de entrega.
- **Fracionado:** uma viagem só de coletas no início do dia e outra viagem só de entregas, ou as duas misturadas na mesma rota.

Regras de transição:

- O status `coletada` da entrega é disparado quando a parada de coleta correspondente é concluída.
- Quando a viagem passa para `em andamento` (motorista inicia a primeira parada), todas as entregas com parada de entrega nessa viagem passam para `em rota` (exceto as que ainda aguardam coleta na própria viagem, que passam a `em rota` após a coleta).

## Tamanho do projeto

São 5 aplicações (core-api, console, PWA do motorista, tracking-service, notification-worker) e 3 peças de infraestrutura (Postgres, RabbitMQ, SeaweedFS).
Para uma pessoa só, está no limite. A ordem de construção abaixo entrega valor a cada passo; se o prazo apertar, o notification-worker pode começar como um consumidor dentro do próprio core e virar serviço em Go depois.

## Fluxos críticos

### 1. Baixa da entrega com fila offline

```mermaid
sequenceDiagram
    participant M as PWA do motorista
    participant IDB as IndexedDB
    participant C as core-api
    participant S3 as Armazenamento

    M->>IDB: salva ação {id: UUID, tipo: entregue, horário} + Blob da foto/assinatura
    Note over M: sem sinal: ação e mídia ficam na fila local
    Note over M: sinal voltou: inicia sincronização
    M->>C: pede URL assinada para a foto/assinatura
    C-->>M: URL temporária
    M->>S3: envia foto do canhoto e assinatura
    M->>C: POST /driver/actions (Idempotency-Key = UUID, chaves S3)
    C->>C: já processou esse UUID? devolve o resultado anterior
    C->>C: valida transição e grava evento + outbox na mesma transação
    C-->>M: 200 ou 409 (conflito)
    M->>IDB: remove ação e Blobs da fila
```

Decisões (ADR-007):

- **Idempotência:** o UUID gerado no aparelho é a chave. Reenviar a mesma ação devolve o mesmo resultado, sem duplicar a baixa.
- **Mídia offline:** foto e assinatura ficam salvas como `Blob` no `IndexedDB` enquanto não há sinal; o pedido de URL assinada e o upload para o S3 ocorrem apenas na sincronização. Caso `POST /driver/actions` retorne `409`, uma política de ciclo de vida no bucket limpa arquivos órfãos não referenciados em `proofs`.
- **Limites do navegador (principalmente iOS):**
  - o Safari pode apagar dados guardados por páginas não instaladas depois de alguns dias sem uso, e não oferece Background Sync;
  - por isso a PWA **pede para ser instalada na tela inicial** na primeira abertura, **sincroniza sempre que abre** e a cada ação, e mostra um aviso visível de "N itens pendentes de envio";
  - a foto é **comprimida no aparelho** (ex.: lado maior com 1600 px, JPEG ~70%) antes de ir para o `IndexedDB`, para não estourar a cota de armazenamento.
- **Horário:** guardar o horário do aparelho (quando aconteceu) e o do servidor (quando chegou). O histórico mostra o horário do aparelho.
- **Conflito:** os estados `entregue` e `ocorrência` são **finais para o motorista**. Se o operador mudou algo enquanto o motorista estava sem sinal, o servidor responde `409`, a PWA mostra o motivo e o caso fica para o operador resolver. O operador pode reabrir uma entrega, e isso fica registrado no histórico.
- **Posições GPS offline:** ficam no aparelho por até 24 horas e são enviadas em lote com o horário original. As mais antigas são descartadas.
- **Token expirado na volta do sinal:** a PWA renova o token de acesso antes de sincronizar (ver "Segurança"). Se o link tiver sido revogado, os itens pendentes continuam guardados e o motorista vê o aviso para falar com o operador.

### 2. Publicação confiável de eventos (padrão outbox, ADR-004)

O core grava a mudança de status e o evento em `outbox_events` **na mesma transação**. No MVP, um job `@Scheduled` dentro do próprio `core-api` lê `outbox_events` e publica no RabbitMQ (evitando um serviço extra de *relay* neste estágio).
Isso evita o clássico "salvou no banco mas o evento se perdeu" (ou o contrário).

Detalhes para funcionar com mais de uma instância do core:

- O job lê um lote com `SELECT ... WHERE publicado_em IS NULL ORDER BY criado_em LIMIT n FOR UPDATE SKIP LOCKED`: duas instâncias nunca pegam o mesmo evento.
- Só marca `publicado_em` depois da confirmação do RabbitMQ (*publisher confirms*).
- A entrega continua sendo **pelo menos uma vez** (pode haver reenvio após uma falha), por isso os consumidores são idempotentes com `processed_events`.
- Eventos publicados há mais de 7 dias são apagados por um job de limpeza.

### 3. Contrato dos eventos (API pública do open core)

Os módulos pagos e integrações futuras dependem dos eventos, então eles são um **contrato público** e ficam documentados em `docs/eventos.md`.

Envelope (inspirado no CloudEvents):

```json
{
  "id": "0193f1c2-...",
  "type": "entrega.concluida",
  "version": 1,
  "company_id": "...",
  "occurred_at": "2026-11-27T14:03:00Z",
  "data": { "shipment_id": "...", "tracking_code": "...", "proof_id": "..." }
}
```

Regras de versionamento:

- Adicionar campo opcional em `data` não muda a versão.
- Remover ou mudar o significado de um campo cria uma **nova versão** (`entrega.concluida.v2`), publicada em paralelo com a anterior durante a migração.
- A routing key inclui a versão: `entrega.concluida.v1`.

Eventos do MVP:

| Evento | Quem publica | Quem consome |
|---|---|---|
| `entrega.criada.v1` | core | — (futuro: notificar destinatário) |
| `entrega.status_alterado.v1` | core | futuro: painel de atrasos, webhooks |
| `entrega.concluida.v1` | core | notification-worker (e-mail com comprovante) |
| `viagem.iniciada.v1` / `viagem.finalizada.v1` | core | futuro: relatórios |
| `posicao.recebida.v1` (amostrado) | tracking-service | futuro: cercas eletrônicas |

## Segurança e multiempresa

- **Multiempresa** (ADR-005): banco compartilhado com coluna `company_id` em todas as tabelas, aplicada automaticamente pelo Hibernate (multi-tenancy por discriminador). **Teste automatizado obrigatório:** um usuário de uma empresa nunca vê dados de outra.
  - Fazer um *spike* logo no início para confirmar que o modo discriminador funciona com Panache na versão do Quarkus escolhida.
  - **Referências entre tabelas incluem o `company_id`** (ADR-015): o banco recusa uma entrega que aponte para cliente ou local de outra empresa.
  - **Consultas SQL nativas não recebem o filtro automaticamente.** Regra: evitar SQL nativo no core; quando for inevitável, o `company_id` entra explicitamente e o teste de isolamento cobre a consulta.
- **Escritório** (ADR-014): login com e-mail e senha (bcrypt), emitindo JWT RS256 (SmallRye JWT) com a empresa no claim `company_id`. A empresa de cada requisição vem só do token assinado. Papéis: dono e operador.
- **Motorista** (ADR-006 e ADR-016): sem conta, em duas etapas:
  1. O operador gera um **link com um código opaco** por viagem (não é um JWT), com validade até o fim do dia seguinte, enviado por WhatsApp manualmente no MVP. O core guarda só o **hash** do código em `driver_access_links`.
  2. Ao abrir o link, a PWA troca o código por um **token de acesso curto (15 minutos)**, que vale só para aquela viagem, e remove o código da URL (`history.replaceState`). A página usa `Referrer-Policy: no-referrer`.
  - O token curto é renovado pelo core enquanto o link estiver válido. O core e o tracking-service aceitam o mesmo token, validado pela chave pública.
  - **Revogar = o core recusar a renovação.** O tracking-service não precisa saber de revogação: o token expira em no máximo 15 minutos.
- **Rastreio público:** o código de rastreio é aleatório e longo (não sequencial), e a página mostra só o necessário: status, previsão e cidade, sem endereço completo nem dados do destinatário (LGPD).
  - **Limite de requisições** por IP no endpoint público, para impedir tentativas de adivinhar códigos.
- **Localização do motorista (LGPD):**
  - coletada **só durante uma viagem em andamento**, nunca fora dela;
  - aviso claro ao motorista na primeira abertura, explicando o que é coletado e para quê;
  - **retenção de 90 dias** das posições (política de retenção do TimescaleDB ou remoção das partições antigas), depois apenas dados agregados.
- **Segredos** só por variáveis de ambiente, com `.env.example` no repositório.

## Open core: como os módulos pagos se encaixam

- O core público expõe **eventos** e uma **API interna**. Módulos pagos são **serviços separados**, em repositório privado, que consomem eventos e chamam a API. O core não depende deles.
- O core tem uma tabela de **plano e recursos liberados por empresa** (`companies.plano`) e bloqueia o que não está no plano. Os limites do plano grátis (2 usuários, 5 motoristas) ficam no core.
- **Licença do core** (ADR-010, aceita): AGPL-3.0, para impedir que alguém pegue o código e venda como serviço fechado. Módulos pagos sob licença comercial própria; licença dupla do core possível porque o projeto não aceita contribuições externas.

## Estrutura do repositório `boleia-core`

```
boleia-core/
├── apps/
│   ├── core-api/            # Quarkus
│   ├── console/             # Angular
│   └── driver/              # React PWA (motorista + rastreio público)
├── services/
│   ├── tracking-service/    # Go
│   └── notification-worker/ # Go
├── deploy/
│   ├── docker-compose.yml   # sobe tudo com um comando
│   └── seed/                # dados de demonstração
├── docs/
│   ├── adr/                 # decisões técnicas
│   ├── eventos.md           # contrato público dos eventos
│   └── arquitetura.md
├── .github/workflows/       # CI por app (testes + build de imagem)
└── README.md
```

## Testes

| Nível | O quê |
|---|---|
| Unitário | Máquina de estados da entrega e da viagem (todas as transições válidas e inválidas) |
| Integração | Quarkus com Testcontainers (Postgres e RabbitMQ): outbox publicando, outbox com duas instâncias sem duplicar, isolamento entre empresas (inclusive consultas nativas), idempotência das ações, renovação de token recusada após revogação |
| Go | Validação do lote de posições, token inválido ou expirado, descarte de posições antigas, `last-positions` filtrando por empresa, mensagem indo para a DLQ após N falhas |
| Ponta a ponta | Fluxo feliz: criar entrega → montar viagem → motorista dá baixa → e-mail enviado (Playwright) |
| Carga (bônus) | k6 no endpoint de posições, com relatório anexado ao release (ideia do Fleetbase) |

## Deploy (MVP)

- Um servidor pequeno (VPS) com o mesmo `docker-compose`, mais Caddy para HTTPS automático. É barato e não "dorme" como os planos gratuitos.
  - Estimativa: **cerca de 4 GB de RAM** para core-api (JVM), dois serviços Go, Postgres, RabbitMQ, SeaweedFS e Caddy. Compilar o core em modo nativo (GraalVM) reduz bastante a memória, mas aumenta o tempo de build: decidir depois de medir.
- Alternativa sem servidor próprio: serviços gerenciados (fila e Postgres em plano gratuito) e apps em uma plataforma de contêineres. Se o plano gratuito "dormir", avisar no README.
- CI no GitHub Actions: testes a cada push e publicação das imagens no GitHub Container Registry.

## Lista de ADRs

| Nº | Decisão | Registro |
|---|---|---|
| 001 | Quarkus no core | [001-quarkus-no-core.md](adr/001-quarkus-no-core.md) |
| 002 | Go para a ingestão de posições e notificações | [002-go-para-tracking-e-notificacoes.md](adr/002-go-para-tracking-e-notificacoes.md) |
| 003 | RabbitMQ como fila, com exchange *topic*, retry e DLQ | [003-rabbitmq-como-fila.md](adr/003-rabbitmq-como-fila.md) |
| 004 | Padrão outbox com `SKIP LOCKED` e entrega pelo menos uma vez | [004-outbox-com-skip-locked.md](adr/004-outbox-com-skip-locked.md) |
| 005 | Multiempresa por coluna `company_id` (e a regra para SQL nativo) | [005-multiempresa-por-company-id.md](adr/005-multiempresa-por-company-id.md) |
| 006 | Motorista entra por link com código opaco trocado por token curto | [006-acesso-motorista-por-link-e-token-curto.md](adr/006-acesso-motorista-por-link-e-token-curto.md) |
| 007 | Fila offline com idempotência, regra de conflito e limites do iOS | [007-fila-offline-com-idempotencia-e-conflito.md](adr/007-fila-offline-com-idempotencia-e-conflito.md) |
| 008 | Posições GPS em schema próprio com TimescaleDB (plano B: particionamento nativo) | [008-posicoes-gps-timescaledb-schema-proprio.md](adr/008-posicoes-gps-timescaledb-schema-proprio.md) |
| 009 | Fotos enviadas direto para S3 por URL assinada | [009-upload-direto-s3-url-assinada.md](adr/009-upload-direto-s3-url-assinada.md) |
| 010 | Licença AGPL-3.0 no core | [010-licenca-agpl-3-no-core.md](adr/010-licenca-agpl-3-no-core.md) |
| 011 | GPS pela web registrado por ação; rastreio contínuo só com app nativo (Flutter) | [011-gps-web-por-acao-nativo-flutter-depois.md](adr/011-gps-web-por-acao-nativo-flutter-depois.md) |
| 012 | Contrato e versionamento dos eventos | [012-contrato-e-versionamento-de-eventos.md](adr/012-contrato-e-versionamento-de-eventos.md) |
| 013 | IDs UUID v7 gerados na aplicação | [013-ids-uuid-v7.md](adr/013-ids-uuid-v7.md) |
| 014 | Login do escritório com JWT RS256 e empresa vinda do token | [014-login-jwt-rs256.md](adr/014-login-jwt-rs256.md) |
| 015 | Chaves estrangeiras compostas com company_id | [015-chaves-estrangeiras-compostas-por-empresa.md](adr/015-chaves-estrangeiras-compostas-por-empresa.md) |
| 016 | Detalhes do link do motorista (fragmento da URL, hash, troca em duas transações) | [016-link-do-motorista-detalhes.md](adr/016-link-do-motorista-detalhes.md) |
| 017 | REST com contrato OpenAPI; gRPC e GraphQL quando houver caso de uso | [017-rest-com-openapi-sem-grpc-nem-graphql.md](adr/017-rest-com-openapi-sem-grpc-nem-graphql.md) |
| 018 | PWA do motorista: ações, fila offline e entrega da PWA | [018-pwa-do-motorista-baixa-e-fila-offline.md](adr/018-pwa-do-motorista-baixa-e-fila-offline.md) |
| 019 | Comprovantes (foto do canhoto e assinatura) separados da baixa | [019-comprovantes-separados-da-baixa.md](adr/019-comprovantes-separados-da-baixa.md) |

## Ordem de construção sugerida

1. Repositório, `docker-compose` com Postgres e RabbitMQ, CI vazio rodando.
2. core-api: *spike* de multiempresa com Panache, depois empresas, login, cadastros e entregas com máquina de estados + testes.
3. Viagens, paradas e link do motorista.
4. PWA do motorista: baixa online, depois a fila offline.
5. tracking-service em Go + mapa no console.
6. Outbox + notification-worker (e-mail).
7. Página pública de rastreio.
8. Dados de demonstração, deploy, README com GIF.
