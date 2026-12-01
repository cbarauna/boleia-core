# ADR-017: REST com contrato OpenAPI; gRPC e GraphQL ficam para quando houver caso de uso

- **Status:** Aceita
- **Data:** 2026-12-01

## Contexto

gRPC e GraphQL foram avaliados para a comunicação do Boleia. Hoje ela é assim:

| Caminho | Como é | Volume |
|---|---|---|
| Console (Angular) → core-api | REST | baixo: telas administrativas |
| PWA do motorista → core e tracking | REST, com fila offline | baixo: GPS só quando o motorista faz uma ação (ADR-011) |
| Página pública de rastreio | REST | picos, mas fácil de cachear |
| core → serviços em Go | eventos no RabbitMQ (ADR-003, ADR-012) | assíncrono |

Não há nenhuma chamada síncrona entre serviços: tudo passa pelos eventos do RabbitMQ.

## Decisão

**Manter REST com JSON e publicar o contrato OpenAPI do core-api** (`/q/openapi`, Swagger UI em `/q/swagger-ui`). O arquivo `docs/api/openapi.yaml` fica versionado, e o CI falha se ele estiver desatualizado. Os clientes do console e da PWA serão gerados dele, com tipos.

Não adotar gRPC nem GraphQL agora.

## Alternativas consideradas

### gRPC

- **Brilharia em:** chamadas síncronas entre serviços, com contrato tipado, Protobuf e streaming.
- **Por que não agora:**
  - Não há chamada síncrona entre serviços. Trocar os eventos por chamadas acoplaria o core aos serviços em Go.
  - O navegador não fala gRPC direto. A PWA e o console precisariam de gRPC-Web com um proxy (Envoy) ou de Connect, o que complica a fila offline (hoje um `fetch` com chave de idempotência).
  - Na operação, exige HTTP/2 no ingress e balanceamento por requisição no Kubernetes. Também não dá para testar com `curl`, e cria um segundo formato de contrato ao lado do JSON dos eventos.
  - O volume (5 motoristas por empresa, GPS só a cada ação) não justifica a economia do Protobuf.
- **Quando reavaliar:**
  - O app Flutter com rastreio contínuo (v2) enviando posições em fluxo para o tracking-service. É o cenário mais defensável, e o Connect-RPC deve ser testado antes, porque também funciona sobre HTTP/1.1.
  - Um módulo pago que precise consultar o core de forma síncrona.

### GraphQL

- **Brilharia em:** telas do console que juntam muitos dados (viagem com paradas, entregas, clientes, locais, motorista e última posição) numa única consulta.
- **Por que não agora:**
  - A empresa da requisição é definida num filtro do JAX-RS (`TenantHttpFilter`), e o endpoint do SmallRye GraphQL não passa por ele. As consultas rodariam com a empresa padrão. A falha seria segura (resultado vazio), mas exigiria mover a resolução da empresa para um bean ligado à requisição, que lê o JWT.
  - Exige checagem de permissão por campo, limite de profundidade e custo das consultas, e agrupamento das consultas ao banco para não cair em N+1.
  - Consultas por `POST` perdem o cache HTTP e de CDN, que importa na página pública de rastreio.
  - Alguns endpoints de leitura feitos para as telas resolvem as necessidades atuais do console.
- **Quando reavaliar:** quando o console tiver muitas telas combinando dados de formas diferentes, ou quando o portal do embarcador e a API do plano pago pedirem consultas flexíveis. Nesse caso, GraphQL só para as leituras, mantendo as gravações em REST.

## Consequências

- O contrato tipado entre o front e o back vem do OpenAPI, sem a infraestrutura do gRPC.
- A documentação navegável fica disponível em `/q/swagger-ui`.
- Mudança de rota ou de payload aparece no diff do `docs/api/openapi.yaml`, o que ajuda a revisar quebras de compatibilidade.
