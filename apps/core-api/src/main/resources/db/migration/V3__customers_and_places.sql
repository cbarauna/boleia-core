-- Cadastros: clientes (embarcadores e destinatários) e locais (endereços).

CREATE TABLE customers (
    id            uuid         PRIMARY KEY,
    company_id    varchar(36)  NOT NULL,
    name          varchar(160) NOT NULL,
    -- CPF (11) ou CNPJ (14, pode ter letras), sem pontuação. Opcional.
    document      varchar(14),
    document_type varchar(4),
    email         varchar(254),
    phone         varchar(16),
    -- Alvo das chaves estrangeiras compostas: garante a mesma empresa nas duas pontas.
    CONSTRAINT uk_customers_company_id UNIQUE (company_id, id),
    -- NULL não conflita com NULL: vários clientes sem documento são permitidos.
    CONSTRAINT uk_customers_company_document UNIQUE (company_id, document)
);

CREATE INDEX ix_customers_company_name ON customers (company_id, name);

CREATE TABLE places (
    id         uuid             PRIMARY KEY,
    company_id varchar(36)      NOT NULL,
    label      varchar(120),
    zip_code   varchar(8)       NOT NULL,
    street     varchar(160)     NOT NULL,
    number     varchar(20)      NOT NULL,
    complement varchar(120),
    district   varchar(120),
    city       varchar(120)     NOT NULL,
    state      varchar(2)       NOT NULL,
    latitude   double precision,
    longitude  double precision,
    CONSTRAINT uk_places_company_id UNIQUE (company_id, id)
);

CREATE INDEX ix_places_company_city ON places (company_id, city);

-- Entregas passam a apontar para cliente e locais da MESMA empresa.
-- NOT VALID: vale para linhas novas e alteradas, sem checar as entregas já gravadas
-- (bancos de desenvolvimento podem ter entregas com ids soltos, de antes dos cadastros).
-- Para conferir as antigas depois: ALTER TABLE shipments VALIDATE CONSTRAINT <nome>;
ALTER TABLE shipments
    ADD CONSTRAINT fk_shipments_customer
        FOREIGN KEY (company_id, customer_id) REFERENCES customers (company_id, id) NOT VALID,
    ADD CONSTRAINT fk_shipments_origin
        FOREIGN KEY (company_id, origin_place_id) REFERENCES places (company_id, id) NOT VALID,
    ADD CONSTRAINT fk_shipments_destination
        FOREIGN KEY (company_id, destination_place_id) REFERENCES places (company_id, id) NOT VALID;

CREATE INDEX ix_shipments_customer ON shipments (company_id, customer_id);
