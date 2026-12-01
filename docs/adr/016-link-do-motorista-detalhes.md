# ADR-016: Detalhes do link do motorista

- **Status:** Aceita
- **Data:** 2026-12-01
- **Complementa:** ADR-006

## Contexto

O ADR-006 definiu o acesso do motorista: um código opaco trocado por um token de 15 minutos. Ao implementar, quatro pontos precisaram de decisão: onde o código vai na URL, como ele é guardado, como a troca descobre a empresa e o que o token permite.

## Decisão

- **O código vai no fragmento da URL** (`https://…/motorista#<código>`), não na query string. O navegador nunca envia o fragmento ao servidor nem no cabeçalho `Referer`, então o código não aparece em log de proxy, de CDN ou do próprio servidor da PWA. A PWA lê o fragmento, troca pelo token e o apaga com `history.replaceState`.
- **Código de 256 bits aleatórios** (32 bytes, 43 caracteres em base64url). O banco guarda o **SHA-256** dele. Não há sal nem bcrypt, porque não é uma senha escolhida por pessoa e não dá para adivinhar por força bruta.
- **Validade até o fim do dia seguinte no fuso da operação** (`BOLEIA_TIMEZONE`, padrão `America/Sao_Paulo`).
- **A troca acontece antes de saber a empresa.** A tabela `driver_access_links` não usa o discriminador do Hibernate, e a troca roda em duas transações. A primeira acha o link pelo hash. A segunda abre já com a empresa do link, porque o Hibernate fixa a empresa da sessão quando ela abre.
- **Token do motorista:** `groups = MOTORISTA`, `sub` = motorista, com `company_id`, `trip_id` e `link_id`. Ele só abre `/v1/driver/*`, e as rotas do escritório exigem `DONO` ou `OPERADOR`. A renovação confere o link pelo `link_id`: link revogado ou expirado, ou viagem finalizada, recebe 401.
- **Revogar** marca todos os links ativos da viagem. O operador pode gerar um link novo para outro motorista.
- **Respostas com código ou token** levam `Cache-Control: no-store`.

## Alternativas consideradas

- **Código na query string (`?c=…`):** apareceria em logs e no `Referer` até o `replaceState` rodar.
- **Tabela de links com o discriminador:** exigiria saber a empresa antes da troca, por exemplo pondo o id da empresa na URL, o que expõe um dado sem necessidade.
- **Lista de tokens revogados consultada a cada requisição:** daria revogação imediata, mas o tracking-service passaria a depender do core. Os 15 minutos de exposição são aceitos no ADR-006.

## Consequências

- Um link reenviado por engano continua valendo até expirar ou ser revogado: o operador deve revogar ao trocar de motorista.
- Dois motoristas com o mesmo link entram na mesma viagem. Quando as ações do motorista forem registradas com `link_id` e `driver_id` (passo 4), vai dar para auditar isso.
