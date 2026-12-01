# ADR-018: PWA do motorista: ações, fila offline e entrega da PWA

- **Status:** Aceita
- **Data:** 2026-12-01
- **Complementa:** ADR-006, ADR-007, ADR-011 e ADR-016

## Contexto

A primeira versão da PWA do motorista (passo 4 do roadmap) exigiu decisões que os ADRs anteriores deixaram em aberto: o efeito de cada ação nas entregas e na viagem, o que acontece depois de muito tempo sem sinal, e como servir a PWA sem que ela dependa da API para abrir.

## Decisão

### No core-api (`POST /v1/driver/actions`)

- **Três ações:**
  - `INICIAR`: chegou na parada;
  - `CONCLUIR`: coletou ou entregou, com o nome de quem recebeu, opcional;
  - `OCORRENCIA`: não deu certo, com o motivo obrigatório.
- **Idempotência pela resposta guardada.** A `Idempotency-Key` é a chave de `driver_actions`, e a resposta de cada ação fica gravada: 200 aplicada, 409 conflito ou 422 inválida. O reenvio devolve a mesma resposta com `replayed: true`. A mesma chave usada em outra parada ou outro tipo de ação recebe 409 e não é gravada.
- **A primeira ação inicia a viagem**, mesmo que ela própria dê conflito, porque o motorista já está rodando. Ao iniciar, as entregas sem coleta nesta viagem passam a "em rota". As que têm coleta passam a "em rota" quando a coleta é concluída.
- **Coleta que não deu:** a parada fica com falha, mas a carga continua "criada" e pode entrar numa nova coleta. A máquina de estados da entrega não tem "ocorrência" antes da coleta.
- **Horário:** vale o horário do aparelho, que é quando aconteceu, desde que não esteja mais de 5 minutos no futuro. O servidor grava também quando a ação chegou.
- **As ações da mesma viagem são serializadas** por `SELECT ... FOR UPDATE` na linha da viagem.
- **Retenção (LGPD):** uma tarefa diária apaga latitude, longitude e precisão das ações com mais de 90 dias (`LOCATION_RETENTION_DAYS`). A ação continua registrada; só sai o "onde".

### Na PWA (`apps/driver`)

- **O código do link fica guardado no aparelho (IndexedDB).** O token dura 15 minutos, e a renovação exige um token ainda válido. Depois de mais tempo sem sinal, a PWA troca o código de novo. Guardar o código não aumenta a exposição: ele já está no histórico do WhatsApp. Revogar o link continua cortando o acesso.
- **Fila em IndexedDB enviada em ordem, uma ação por vez:**
  - 200 tira a ação da fila;
  - 409 ou 422 a marca para o motorista ver o motivo;
  - 401 pede outro token e tenta de novo uma vez;
  - sem sinal ou erro 5xx param o envio, que é retomado depois sem perder a ordem.
- **Limite de 15 segundos por requisição.** Com sinal ruim, a requisição costuma ficar pendurada em vez de falhar. Sem limite, a fila parava e a tela seguia mostrando "Com sinal".
- **Quando sincroniza:** ao abrir o app, depois de cada ação, quando o sinal volta, quando o app volta para a frente e a cada 30 segundos. Não usa Background Sync, que o iOS não tem.
- **O que o motorista vê:** a ação aparece aplicada na hora, marcada como "aguardando sinal", e há um contador de pendências sempre visível.
- **GPS só no toque, com limite de 6 segundos.** Se o GPS demorar ou a permissão for negada, a ação segue sem posição.

### Entrega da PWA

- **nginx sem root** (`nginx-unprivileged`), servindo a PWA em `/motorista/` e repassando `/v1` ao core-api no mesmo endereço, sem CORS.
- **O nginx resolve o core-api a cada requisição.** Com o nome fixo, o nginx não sobe se o core-api estiver fora do ar, e a PWA cairia junto. Em Kubernetes, use o nome completo do Service.
- **Do link sem barra final para `/motorista/`, redirecionamento 302, nunca 301.** O 301 fica no cache do navegador, e um erro de configuração ficaria preso no celular do motorista. Isso aconteceu no teste.
- **Cabeçalhos:**
  - `Referrer-Policy: no-referrer` e uma CSP só `'self'`;
  - `Cache-Control: no-cache` no service worker, no manifesto e no `index.html`;
  - cache longo nos arquivos com hash no nome.
- **O service worker guarda só a casca do app.** A API nunca vai para o cache, porque os dados da viagem ficam no IndexedDB.

## Alternativas consideradas

- **Renovar o token sem um token válido, só com o id do link:** seria uma segunda credencial, e menos protegida que o código.
- **Background Sync:** não funciona no iOS, onde está boa parte dos motoristas.
- **Desfazer o início da viagem quando a primeira ação dá conflito:** o motorista já saiu, e a viagem aparecer como planejada enganaria o operador.

## Consequências

- O operador vê a viagem em andamento a partir do primeiro toque do motorista.
- Com o app fechado no iOS, nada é enviado até ele ser aberto de novo. O contador de pendências e o aviso de "não apague o app" mitigam isso.
- Pendências desta etapa:
  - foto do canhoto e assinatura, com upload direto ao S3 (ADR-009; feito no ADR-019);
  - envio das posições ao tracking-service (passo 5);
  - pedido de instalação na tela inicial no iOS (ADR-007, item 5);
  - manifestos Kubernetes da PWA.
