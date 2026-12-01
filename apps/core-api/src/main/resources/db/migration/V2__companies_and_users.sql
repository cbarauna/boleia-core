-- Empresas (tenants) e usuários do escritório.
-- users não usa o discriminador do Hibernate: o login procura o e-mail em todas as empresas.
-- Toda consulta a users fora do login precisa filtrar company_id explicitamente (ADR-005).

CREATE TABLE companies (
    id         uuid         PRIMARY KEY,
    name       varchar(120) NOT NULL,
    plan       varchar(20)  NOT NULL,
    created_at timestamp(6) with time zone NOT NULL
);

CREATE TABLE users (
    id            uuid         PRIMARY KEY,
    company_id    uuid         NOT NULL REFERENCES companies (id),
    name          varchar(120) NOT NULL,
    -- Gravado sempre em minúsculas: o índice único vale sem diferenciar maiúsculas.
    email         varchar(254) NOT NULL,
    password_hash varchar(100) NOT NULL,
    role          varchar(20)  NOT NULL,
    created_at    timestamp(6) with time zone NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE INDEX ix_users_company ON users (company_id);
