# ADR-014: Login do escritório com JWT RS256 e empresa vinda do token

- **Status:** Aceita
- **Data:** 2026-12-01

## Contexto

Até aqui, a empresa (tenant) de cada requisição vinha do cabeçalho `X-Company-Id`, que qualquer cliente podia preencher com o id de outra transportadora. A arquitetura já previa login com e-mail e senha emitindo JWT, com os papéis dono e operador, e previa que o tracking-service em Go validasse tokens só com a chave pública.

## Decisão

- **Cadastro público** (`POST /v1/auth/signup`): cria a empresa (plano grátis) e o usuário dono, e devolve o token.
- **Login** (`POST /v1/auth/login`): e-mail e senha. E-mail inexistente e senha errada recebem a mesma resposta 401. Quando o e-mail não existe, o servidor gasta o mesmo tempo de uma verificação real, para o tempo de resposta não revelar quem tem conta.
- **Senhas com bcrypt, custo 12.** A senha precisa ter de 8 caracteres a 72 bytes: acima disso o bcrypt truncaria em silêncio.
- **JWT assinado com RS256**, válido por 8 horas (`JWT_LIFESPAN`), com os claims `sub` (usuário), `upn` (e-mail), `groups` (papel: `DONO` ou `OPERADOR`), `company_id` e `name`.
- **A empresa da requisição vem só do claim `company_id` do token assinado.** O cabeçalho `X-Company-Id` deixou de existir, e um teste garante que enviá-lo não muda nada.
- **Rotas de negócio exigem papel** (`@RolesAllowed`): sem token ou com token inválido, a resposta é 401.
- **Chaves no ambiente** (`JWT_PRIVATE_KEY`, `JWT_PUBLIC_KEY`), em base64 numa linha, geradas por `deploy/gen-jwt-keys.sh`. Sem elas a aplicação não sobe. Ao subir, ela assina e valida um token de teste: chave inválida ou par trocado também impedem a subida. Nos testes, um par novo é gerado a cada execução, e nenhuma chave privada vai para o repositório.
- **A tabela `users` não usa o discriminador do Hibernate**, porque o login procura o e-mail em todas as empresas. O e-mail é único no sistema todo. Qualquer outra consulta a `users` filtra `company_id` explicitamente (ADR-005).

## Alternativas consideradas

- **HS256 (segredo compartilhado):** mais simples, mas o tracking-service precisaria do segredo, e com ele poderia emitir tokens.
- **Provedor de identidade (Keycloak, Auth0, Cognito):** resolve recuperação de senha, MFA e SSO, mas é mais um serviço para operar, ou mais um custo, num MVP de uma pessoa só. Dá para migrar depois: as rotas só dependem de um JWT com `company_id` e `groups`.
- **Sessão com cookie no servidor:** exigiria um estado compartilhado entre réplicas e não serve para o tracking-service validar sozinho.
- **Argon2id em vez de bcrypt:** é o mais recomendado hoje, mas o bcrypt já vem no Quarkus (`quarkus-elytron-security-common`) e é adequado com custo 12.

## Consequências

- Um token vale até expirar: não há logout no servidor nem revogação imediata. Desativar um usuário só tem efeito no próximo login, até 8 horas depois. Se isso pesar, a saída é token curto com renovação (como já é feito com o motorista).
- Trocar as chaves invalida todos os tokens: todo mundo faz login de novo.
- Pendências conhecidas: limite de tentativas de login por IP e por e-mail, recuperação de senha, convite de operadores pelo dono e aplicação dos limites do plano.
