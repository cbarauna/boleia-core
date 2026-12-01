package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.TenantId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "shipments")
public class ShipmentEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @Column(name = "customer_id", nullable = false)
    public UUID customerId;

    @Column(name = "origin_place_id", nullable = false)
    public UUID originPlaceId;

    @Column(name = "destination_place_id", nullable = false)
    public UUID destinationPlaceId;

    @Column(name = "tracking_code", length = 32, nullable = false, unique = true)
    public String trackingCode;

    @Column(name = "expected_delivery_at")
    public Instant expectedDeliveryAt;

    @Column(nullable = false)
    public int packages;

    @Column(name = "weight_kg", nullable = false)
    public double weightKg;

    @Column(name = "invoice_number", length = 64)
    public String invoiceNumber;

    @Column(length = 32, nullable = false)
    public String status;

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("occurredAt ASC")
    public List<ShipmentEventEntity> events = new ArrayList<>();
}
