package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

@Entity
@Table(name = "trip_stops")
public class TripStopEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    public TripEntity trip;

    @Column(name = "shipment_id", nullable = false)
    public UUID shipmentId;

    @Column(name = "type", length = 8, nullable = false)
    public String type;

    @Column(name = "sequence", nullable = false)
    public int sequence;

    @Column(name = "status", length = 10, nullable = false)
    public String status;
}
