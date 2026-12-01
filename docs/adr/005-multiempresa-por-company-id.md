# ADR-005: Multiempresa por coluna company_id

- **Status:** Aceita
- **Data:** 2026-11-27

## Contexto

O Boleia é um SaaS multi-tenant para pequenas transportadoras. Vazamento de dados entre empresas é inaceitável, mas manter um banco ou schema separado por transportadora encarece migrações e conexões no MVP.

## Decisão

Adotar banco compartilhado com **coluna `company_id` explícita em todas as tabelas de negócio** (incluindo tabelas filhas e `tracking.positions`), aplicada automaticamente pelo Hibernate por discriminador (`@TenantId`).

## Regras obrigatórias

1. Evitar SQL nativo no `core-api`; quando inevitável, filtrar explicitamente por `company_id`.
2. Manter **teste automatizado de integração** garantindo que um usuário da empresa A nunca leia ou altere dados da empresa B (inclusive em consultas nativas).
3. Validar em *spike* inicial o comportamento do discriminador com Panache na versão do Quarkus usada.

## Consequências

- **Positivas:** esquema único para migrar, baixo custo operacional e consultas de retenção simples sem *joins* extras.
- **Negativas:** exige disciplina constante em consultas nativas e serviços fora do Hibernate (`tracking-service`).
