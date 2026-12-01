# ADR-001: Quarkus no core-api

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

O `core-api` concentra o domínio de negócio do Boleia: empresas, usuários, cadastros, entregas, viagens, máquina de estados, comprovantes, controle de acesso e publicação de eventos. É um serviço com regras de transição rigorosas, validações, transações ACID e necessidade de testes de integração confiáveis.

## Decisão

Adotar **Quarkus (Java)** com Quarkus REST, Hibernate ORM com Panache, Hibernate Validator e SmallRye JWT / Reactive Messaging.

## Alternativas consideradas

- **Go no core:** reduziria o número de linguagens do projeto, mas exigiria mais código manual para ORM, multi-tenancy, validações declarativas e máquina de estados transacional.
- **Spring Boot:** ecossistema semelhante, porém com maior consumo de memória em VPS pequena (meta de ~4 GB para toda a stack no MVP).

## Consequências

- **Positivas:** produtividade alta em regras de domínio, ecossistema maduro para Postgres/RabbitMQ/Testcontainers, baixo tempo de subida e opção futura de compilação nativa (GraalVM).
- **Negativas:** o projeto passa a usar duas stacks principais no backend (Java/Quarkus e Go).
