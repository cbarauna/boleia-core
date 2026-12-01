# ADR-013: Identificadores UUID v7 gerados na aplicação

- **Status:** Aceita
- **Data:** 2026-12-01

## Contexto

As chaves primárias são `uuid`, geradas no domínio antes de gravar. Isso permite montar o agregado e os eventos sem ir ao banco. Até aqui eram UUID v4 (`UUID.randomUUID()`), totalmente aleatórios.

Com o v4, cada inserção cai num ponto qualquer do índice B-tree da chave primária. Nas tabelas que mais crescem (histórico de status, outbox e, depois, posições de GPS), isso espalha escritas por páginas antigas, aumenta o cache necessário e fragmenta o índice.

## Decisão

Gerar todos os IDs do core-api como **UUID versão 7** (RFC 9562), pela classe `br.com.boleia.core.domain.shared.Ids` (`Ids.newId()`):

- 48 bits de horário em milissegundos, versão, variante e o resto aleatório (`SecureRandom`);
- dentro do mesmo milissegundo, 12 bits viram contador, para que os IDs de uma mesma JVM sejam sempre crescentes.

A coluna continua `uuid` no Postgres: nenhuma migração é necessária, e IDs v4 já gravados convivem com os novos.

Os serviços em Go seguem a mesma regra quando gerarem IDs (por exemplo, `uuid.NewV7()` do `github.com/google/uuid`).

## Alternativas consideradas

- **Manter o v4:** simples, mas com o custo de índice descrito acima.
- **`uuidv7()` do Postgres:** só existe no Postgres 18 (usamos o 17) e obrigaria a ir ao banco para saber o ID.
- **Biblioteca (`uuid-creator`):** funciona, mas é uma dependência a mais para cerca de 30 linhas de código.
- **Estilo do `@UuidGenerator` do Hibernate:** o Hibernate 7.4 não tem um estilo v7 explícito, e os IDs nascem no domínio, fora do Hibernate.
- **Chave `bigint` sequencial:** a melhor para o índice, mas expõe volume de negócio, colide entre ambientes e exige ir ao banco para obter o ID.

## Consequências

- Inserções vão para o fim do índice, e os IDs saem em ordem de criação, o que ajuda na paginação por cursor e na depuração.
- **O ID revela o horário de criação.** O rastreio público usa o código de rastreio (`BOL-…`), nunca o ID. Qualquer ID exposto fora da empresa dona deve levar isso em conta.
- Entre réplicas, a ordem é só aproximada (depende do relógio de cada máquina). Nada deve depender de ordem exata pelo ID; para isso existe `occurred_at`.
- Para comparar UUIDs em Java, use a forma textual ou os bytes sem sinal: `UUID.compareTo` compara `long` com sinal e não segue a ordem do Postgres.
