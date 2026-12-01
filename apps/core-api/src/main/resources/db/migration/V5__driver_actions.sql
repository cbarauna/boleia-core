-- Ações do motorista (ADR-007). O id é a Idempotency-Key gerada no aparelho:
-- reenviar a mesma ação devolve a resposta guardada, sem aplicar de novo.
-- latitude/longitude são dados de localização (LGPD): entram na retenção de 90 dias.

CREATE TABLE driver_actions (
    id            uuid         PRIMARY KEY,
    company_id    varchar(36)  NOT NULL,
    trip_id       uuid         NOT NULL,
    stop_id       uuid         NOT NULL,
    driver_id     uuid         NOT NULL,
    link_id       uuid         NOT NULL,
    type          varchar(12)  NOT NULL,
    note          varchar(500),
    receiver_name varchar(120),
    -- Horário do aparelho (quando aconteceu) e do servidor (quando chegou).
    occurred_at   timestamp(6) with time zone NOT NULL,
    received_at   timestamp(6) with time zone NOT NULL,
    latitude      double precision,
    longitude     double precision,
    accuracy_m    double precision,
    http_status   integer      NOT NULL,
    response      text         NOT NULL,
    CONSTRAINT fk_driver_actions_trip FOREIGN KEY (company_id, trip_id)
        REFERENCES trips (company_id, id) ON DELETE CASCADE
);

CREATE INDEX ix_driver_actions_trip ON driver_actions (company_id, trip_id, received_at);
