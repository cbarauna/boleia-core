package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.TenantId;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delivery_proofs")
public class DeliveryProofEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @Column(name = "trip_id", nullable = false)
    public UUID tripId;

    @Column(name = "stop_id", nullable = false)
    public UUID stopId;

    @Column(name = "shipment_id", nullable = false)
    public UUID shipmentId;

    @Column(name = "driver_id", nullable = false)
    public UUID driverId;

    @Column(name = "kind", length = 12, nullable = false)
    public String kind;

    @Column(name = "content_type", length = 32, nullable = false)
    public String contentType;

    @Column(name = "size_bytes", nullable = false)
    public long sizeBytes;

    @Column(name = "object_key", length = 200, nullable = false, unique = true)
    public String objectKey;

    @Column(name = "status", length = 10, nullable = false)
    public String status;

    @Column(name = "captured_at", nullable = false)
    public Instant capturedAt;

    @Column(name = "requested_at", nullable = false)
    public Instant requestedAt;

    @Column(name = "uploaded_at")
    public Instant uploadedAt;
}
