# ADR-009: Fotos e assinaturas enviadas direto para S3 por URL assinada

- **Status:** Aceita
- **Data:** 2026-11-27
- **Detalhada por:** ADR-019 (o comprovante vai depois da ação, como recurso próprio, e não junto dela)

## Contexto

Canhotos e assinaturas são arquivos binários enviados por conexões móveis instáveis. Trafegar esses arquivos através da `core-api` consumiria memória, threads e banda desnecessariamente.

## Decisão

Usar armazenamento compatível com **S3** (SeaweedFS no ambiente local, Cloudflare R2 ou equivalente em produção). Na sincronização, a PWA solicita uma **URL pré-assinada** de curta duração ao `core-api`, envia o arquivo diretamente ao bucket e em seguida envia apenas as chaves dos objetos no `POST /driver/actions`.

## Consequências

- **Positivas:** `core-api` fica leve e focado em regras de negócio; o bucket permanece privado (sem acesso anônimo).
- **Negativas:** exige configuração de CORS no bucket e política de ciclo de vida para remover uploads órfãos quando uma ação falha ou retorna `409`.
