package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.TenantId;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "shipment_events")
public class ShipmentEventEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id", nullable = false)
    public ShipmentEntity shipment;

    @Column(name = "previous_status", length = 32)
    public String previousStatus;

    @Column(name = "new_status", length = 32, nullable = false)
    public String newStatus;

    @Column(length = 128, nullable = false)
    public String actor;

    @Column(length = 512)
    public String note;

    @Column(name = "occurred_at", nullable = false)
    public Instant occurredAt;
}
