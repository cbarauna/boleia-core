# ADR-015: Chaves estrangeiras compostas com company_id

- **Status:** Aceita
- **Data:** 2026-12-01

## Contexto

Com os cadastros de clientes e locais, uma entrega passou a apontar para registros de outras tabelas. O filtro do Hibernate (ADR-005) impede que uma empresa *leia* dados de outra, mas não impede que um id de outra empresa seja *gravado* numa referência. Isso poderia acontecer por um bug no código, por uma consulta nativa ou por um serviço fora do Hibernate.

## Decisão

Toda referência entre tabelas de negócio inclui o `company_id`:

- A tabela referenciada tem `UNIQUE (company_id, id)`.
- A referência é `FOREIGN KEY (company_id, x_id) REFERENCES tabela (company_id, id)`.

Assim o próprio banco recusa uma entrega da empresa A que aponte para um cliente ou local da empresa B.

A aplicação também confere antes de gravar e responde 422 com a mensagem certa. As consultas dela já passam pelo filtro da empresa, então um id de outra empresa conta como inexistente.

Quando a chave é criada sobre dados que já existem, ela entra como `NOT VALID`: vale para linhas novas e alteradas, sem checar as antigas. Depois de limpar os dados, `VALIDATE CONSTRAINT` passa a garantir todas as linhas.

## Alternativas consideradas

- **Só a validação na aplicação:** protege o caminho normal, mas não uma consulta nativa ou um bug futuro.
- **Chave estrangeira simples (`customer_id → customers.id`):** garante que o cliente existe, mas não que é da mesma empresa.
- **Row Level Security do Postgres:** protege inclusive leituras, mas exige definir a empresa na sessão do banco a cada transação. Fica como opção se aparecer acesso ao banco fora do core.

## Consequências

- Um índice único a mais por tabela referenciada, `(company_id, id)`.
- Toda nova referência (viagens → motoristas e veículos, paradas → entregas, comprovantes → paradas) segue o mesmo padrão.
- Nos bancos de desenvolvimento antigos, as chaves de `shipments` ficam como `NOT VALID` até as entregas soltas serem apagadas.
