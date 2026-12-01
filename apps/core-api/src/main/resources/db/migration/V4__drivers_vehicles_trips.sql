-- Motoristas, veículos, viagens (romaneios) com paradas e links de acesso do motorista.
-- Referências compostas com company_id (ADR-015).

ALTER TABLE shipments ADD CONSTRAINT uk_shipments_company_id UNIQUE (company_id, id);

CREATE TABLE drivers (
    id         uuid         PRIMARY KEY,
    company_id varchar(36)  NOT NULL,
    name       varchar(120) NOT NULL,
    phone      varchar(16)  NOT NULL,
    type       varchar(10)  NOT NULL,
    CONSTRAINT uk_drivers_company_id UNIQUE (company_id, id)
);

CREATE INDEX ix_drivers_company_name ON drivers (company_id, name);

CREATE TABLE vehicles (
    id         uuid        PRIMARY KEY,
    company_id varchar(36) NOT NULL,
    plate      varchar(7)  NOT NULL,
    type       varchar(20) NOT NULL,
    CONSTRAINT uk_vehicles_company_id UNIQUE (company_id, id),
    CONSTRAINT uk_vehicles_company_plate UNIQUE (company_id, plate)
);

CREATE TABLE trips (
    id           uuid        PRIMARY KEY,
    company_id   varchar(36) NOT NULL,
    driver_id    uuid        NOT NULL,
    -- Opcional: o agregado pode rodar com veículo que a transportadora não cadastrou.
    -- Com vehicle_id nulo, a chave composta não é conferida (MATCH SIMPLE).
    vehicle_id   uuid,
    planned_date date        NOT NULL,
    status       varchar(16) NOT NULL,
    CONSTRAINT uk_trips_company_id UNIQUE (company_id, id),
    CONSTRAINT fk_trips_driver FOREIGN KEY (company_id, driver_id) REFERENCES drivers (company_id, id),
    CONSTRAINT fk_trips_vehicle FOREIGN KEY (company_id, vehicle_id) REFERENCES vehicles (company_id, id)
);

CREATE INDEX ix_trips_company_date ON trips (company_id, planned_date DESC);

CREATE TABLE trip_stops (
    id          uuid        PRIMARY KEY,
    company_id  varchar(36) NOT NULL,
    trip_id     uuid        NOT NULL,
    shipment_id uuid        NOT NULL,
    type        varchar(8)  NOT NULL,
    sequence    integer     NOT NULL,
    status      varchar(10) NOT NULL,
    CONSTRAINT fk_trip_stops_trip FOREIGN KEY (company_id, trip_id)
        REFERENCES trips (company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_stops_shipment FOREIGN KEY (company_id, shipment_id) REFERENCES shipments (company_id, id),
    -- Conferidas no commit: ao trocar as paradas, o Hibernate insere as novas antes de apagar as antigas.
    CONSTRAINT uk_trip_stops_sequence UNIQUE (trip_id, sequence) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT uk_trip_stops_shipment_type UNIQUE (trip_id, shipment_id, type) DEFERRABLE INITIALLY DEFERRED
);

CREATE INDEX ix_trip_stops_shipment ON trip_stops (company_id, shipment_id);

-- Só o hash do código fica no banco (ADR-006).
CREATE TABLE driver_access_links (
    id         uuid        PRIMARY KEY,
    company_id varchar(36) NOT NULL,
    trip_id    uuid        NOT NULL,
    code_hash  varchar(64) NOT NULL,
    expires_at timestamp(6) with time zone NOT NULL,
    revoked_at timestamp(6) with time zone,
    created_at timestamp(6) with time zone NOT NULL,
    CONSTRAINT uk_driver_access_links_code_hash UNIQUE (code_hash),
    CONSTRAINT fk_driver_access_links_trip FOREIGN KEY (company_id, trip_id)
        REFERENCES trips (company_id, id) ON DELETE CASCADE
);

CREATE INDEX ix_driver_access_links_trip ON driver_access_links (company_id, trip_id);
