# PWA do motorista

O motorista abre o link da viagem enviado pelo operador. Não precisa de conta nem de instalar app. A PWA mostra as paradas na ordem e registra **Cheguei**, **Coletei/Entreguei** e **Não deu**, inclusive sem sinal: as ações ficam no celular e são enviadas quando o sinal volta (ADR-007 e ADR-018). Na entrega, tira a foto do canhoto e colhe a assinatura de quem recebeu; os arquivos vão depois da baixa, direto ao bucket (ADR-019).

React 19, Vite, TypeScript, IndexedDB (`idb`) e service worker (`vite-plugin-pwa`).

## Rodar

Com o compose de `deploy/` no ar, a PWA já está em http://localhost:5173/motorista/. Para desenvolver com recarga automática, pare o serviço `driver` do compose (ou mude `DRIVER_PORT`) e rode:

```bash
npm install
npm run dev     # http://localhost:5173/motorista/ ; /v1 vai para o core-api em localhost:8080
```

Para entrar numa viagem, gere o link pelo core-api (`POST /v1/trips/{id}/driver-link`) e abra a URL devolvida.

## Testes e build

```bash
npm test        # filas de ações e comprovantes, token e tela (Vitest com IndexedDB simulado)
npm run build   # checagem de tipos e build com o service worker
```

## Organização

| Arquivo | O que faz |
|---|---|
| `src/session.ts` | lê o código do `#` da URL, guarda no aparelho e mantém um token válido |
| `src/queue.ts` | fila de ações no IndexedDB e envio em ordem, com idempotência |
| `src/proofs.ts` | fila de comprovantes: URL assinada, envio direto ao bucket e confirmação |
| `src/image.ts` | reduz a foto para 1600 px em JPEG e tira os metadados (inclusive o GPS) |
| `src/ProofCapture.tsx` | botões de foto, miniaturas e o quadro de assinatura |
| `src/view.ts` | mostra as ações da fila como já aplicadas, marcadas como "aguardando sinal" |
| `src/api.ts` | chamadas ao core-api, com limite de 15 s por requisição |
| `src/geo.ts` | posição no momento do toque (sem rastreio contínuo) |
| `nginx/` | servidor de produção: PWA em `/motorista/` e `/v1` repassado ao core-api; `PROOFS_ORIGIN` libera o bucket na CSP |

## Dependências

`npm audit` mostrava 4 avisos moderados em `glob` e `minimatch`, usados só no build, pelo `workbox-build`. O `package.json` força versões corrigidas (`overrides`), e o build do service worker foi conferido com elas. O CI falha se aparecer vulnerabilidade de severidade alta.
