-- Entregas e histórico de status (schema core).
-- Espelha ShipmentEntity e ShipmentEventEntity; o Hibernate valida o schema ao subir.

CREATE TABLE shipments (
    id                   uuid             PRIMARY KEY,
    company_id           varchar(36)      NOT NULL,
    customer_id          uuid             NOT NULL,
    origin_place_id      uuid             NOT NULL,
    destination_place_id uuid             NOT NULL,
    tracking_code        varchar(32)      NOT NULL,
    expected_delivery_at timestamp(6) with time zone,
    packages             integer          NOT NULL,
    weight_kg            double precision NOT NULL,
    invoice_number       varchar(64),
    status               varchar(32)      NOT NULL,
    CONSTRAINT uk_shipments_tracking_code UNIQUE (tracking_code)
);

CREATE INDEX ix_shipments_company_status ON shipments (company_id, status);

CREATE TABLE shipment_events (
    id              uuid         PRIMARY KEY,
    company_id      varchar(36)  NOT NULL,
    shipment_id     uuid         NOT NULL REFERENCES shipments (id) ON DELETE CASCADE,
    previous_status varchar(32),
    new_status      varchar(32)  NOT NULL,
    actor           varchar(128) NOT NULL,
    note            varchar(512),
    occurred_at     timestamp(6) with time zone NOT NULL
);

CREATE INDEX ix_shipment_events_shipment ON shipment_events (shipment_id, occurred_at);
