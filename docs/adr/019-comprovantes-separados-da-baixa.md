# ADR-019: Comprovantes (foto do canhoto e assinatura) separados da baixa

- **Status:** Aceita
- **Data:** 2026-12-01
- **Complementa:** ADR-007, ADR-009 e ADR-018

## Contexto

O ADR-009 decidiu o upload direto ao S3 por URL assinada. Ele previa enviar o arquivo primeiro e depois só as chaves dos objetos no `POST /driver/actions`. Ao implementar, isso se mostrou ruim para o motorista sem sinal:

- uma foto de 300 KB num 3G fraco pode levar minutos ou falhar várias vezes;
- presa à ação, ela seguraria a baixa: o escritório não veria a entrega feita, e as ações seguintes da fila (que vão em ordem) ficariam paradas atrás dela;
- a URL assinada vence em minutos e precisa de sinal para ser pedida; não dá para pedir antes, na hora da entrega.

## Decisão

- **O comprovante é um recurso próprio, ligado à parada, enviado depois da ação.** A baixa (poucos bytes) vai primeiro e o escritório já vê a entrega; a foto vai quando o sinal deixar, mesmo depois da viagem finalizada. A entrega sem foto continua válida: câmera quebrada ou recebedor com pressa não travam a rota.
- **Três passos por comprovante:**
  1. `POST /v1/driver/proofs` com o id (UUID gerado no aparelho), a parada, o tipo, o formato e o tamanho. O core-api devolve uma URL de PUT válida por 10 minutos. Pedir de novo com o mesmo id devolve outra URL, ou nenhuma se o arquivo já foi confirmado.
  2. PUT do arquivo direto ao bucket, sem passar pelo core-api.
  3. `POST /v1/driver/proofs/{id}/complete`: o core-api confere no bucket se o objeto existe com o tamanho e o tipo declarados (HEAD) e só então marca como `ENVIADO`. Arquivo diferente do declarado é apagado do bucket.
- **O tamanho e o tipo vão na assinatura** (`content-length` e `content-type` entre os cabeçalhos assinados). O bucket recusa um arquivo maior que o declarado: o limite (3 MB para foto, 512 KB para assinatura) vale no próprio S3, não só no core-api.
- **Formatos:** foto em JPEG ou WebP; assinatura em PNG. Até 6 comprovantes por parada.
- **Na PWA,** a foto da câmera é reduzida para 1600 px em JPEG (de ~3 MB para ~250 KB) antes de ir para a fila. Redesenhar no canvas tira os metadados EXIF, inclusive a localização do GPS gravada pela câmera (LGPD: o local da entrega já vai na ação, com retenção de 90 dias). A assinatura é desenhada com o dedo num canvas de fundo branco.
- **Fila de comprovantes no IndexedDB, separada da de ações.** O arquivo fica guardado como `ArrayBuffer` (Blob no IndexedDB tem falhas em Safari antigo). A sincronização envia as ações, atualiza a viagem na tela e só depois envia os comprovantes, um de cada vez. Bucket fora do ar não esconde a baixa nem marca o app como "sem sinal".
- **Chave do objeto sem dado pessoal:** `comprovantes/{empresa}/{viagem}/{id}.jpg`. A empresa na frente permite apagar tudo de uma empresa.
- **Uploads abandonados:** comprovante pedido e não confirmado em 48 horas é apagado (objeto e linha) por uma tarefa diária. Se o aparelho ainda tiver o arquivo, ele recomeça com o mesmo id.
- **O escritório vê os comprovantes** em `GET /v1/shipments/{id}/proofs`, com links de download de 5 minutos. O bucket continua privado.
- **Dois endereços do S3:** o interno (core-api fala com o bucket) e o público, que vai nas URLs assinadas. No compose, `http://s3:8333` e `http://localhost:8333`.
- **CORS do bucket só para a origem da PWA**, com PUT e GET. A CSP da PWA libera o endereço do bucket em `connect-src`.

## Alternativas consideradas

- **Arquivo antes da ação, chaves na ação (o ADR-009 original):** prende a baixa ao upload, como descrito no contexto.
- **Arquivo pelo core-api (multipart):** ocupa memória e threads da API com binário, e o ADR-009 já descartou.
- **URL de POST com política (presigned POST):** limita o tamanho por faixa, mas o R2 não suporta. O PUT com `content-length` assinado dá o mesmo efeito.
- **Foto obrigatória para dar baixa:** trava a rota em casos reais (câmera, pressa, chuva). A obrigatoriedade pode virar uma opção por empresa depois.

## Consequências

- **Positivas:** a baixa nunca espera a foto; o core-api não toca no binário; o bucket garante o tamanho; reenvios não duplicam arquivos.
- **Negativas:** o escritório pode ver uma entrega feita ainda sem foto, por algum tempo; o aviso "aguardando sinal" na PWA e o contador de comprovantes por parada deixam isso visível.
- O canhoto é prova de entrega e documento fiscal: os comprovantes não entram na retenção de 90 dias da localização. A política de retenção por empresa fica para quando houver exclusão de conta.
- Em celular de verdade, o endereço público do bucket precisa ser alcançável pelo aparelho (no compose local é `localhost`).
