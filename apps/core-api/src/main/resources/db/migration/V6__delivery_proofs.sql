-- Comprovantes da parada: foto do canhoto e assinatura de quem recebeu (ADR-009, ADR-019).
-- O arquivo fica no S3; aqui só os metadados. O id é gerado no aparelho, como a Idempotency-Key
-- das ações: pedir de novo a URL do mesmo comprovante não cria outro.
-- PENDENTE: URL entregue, arquivo ainda não confirmado. ENVIADO: o core-api conferiu o objeto no bucket.

CREATE TABLE delivery_proofs (
    id            uuid         PRIMARY KEY,
    company_id    varchar(36)  NOT NULL,
    trip_id       uuid         NOT NULL,
    stop_id       uuid         NOT NULL,
    shipment_id   uuid         NOT NULL,
    driver_id     uuid         NOT NULL,
    kind          varchar(12)  NOT NULL,
    content_type  varchar(32)  NOT NULL,
    size_bytes    bigint       NOT NULL,
    object_key    varchar(200) NOT NULL,
    status        varchar(10)  NOT NULL,
    -- Horário do aparelho (quando foi tirada), do pedido de URL e da confirmação do envio.
    captured_at   timestamp(6) with time zone NOT NULL,
    requested_at  timestamp(6) with time zone NOT NULL,
    uploaded_at   timestamp(6) with time zone,
    CONSTRAINT uk_delivery_proofs_object_key UNIQUE (object_key),
    CONSTRAINT fk_delivery_proofs_trip FOREIGN KEY (company_id, trip_id)
        REFERENCES trips (company_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_delivery_proofs_shipment FOREIGN KEY (company_id, shipment_id)
        REFERENCES shipments (company_id, id) ON DELETE CASCADE
);

CREATE INDEX ix_delivery_proofs_stop ON delivery_proofs (company_id, stop_id);
CREATE INDEX ix_delivery_proofs_shipment ON delivery_proofs (company_id, shipment_id, status);
-- Limpeza de pendentes antigos (uploads abandonados), de todas as empresas.
CREATE INDEX ix_delivery_proofs_pending ON delivery_proofs (requested_at) WHERE status = 'PENDENTE';
