package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.TenantId;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "driver_actions")
public class DriverActionEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @Column(name = "trip_id", nullable = false)
    public UUID tripId;

    @Column(name = "stop_id", nullable = false)
    public UUID stopId;

    @Column(name = "driver_id", nullable = false)
    public UUID driverId;

    @Column(name = "link_id", nullable = false)
    public UUID linkId;

    @Column(name = "type", length = 12, nullable = false)
    public String type;

    @Column(name = "note", length = 500)
    public String note;

    @Column(name = "receiver_name", length = 120)
    public String receiverName;

    @Column(name = "occurred_at", nullable = false)
    public Instant occurredAt;

    @Column(name = "received_at", nullable = false)
    public Instant receivedAt;

    @Column(name = "latitude")
    public Double latitude;

    @Column(name = "longitude")
    public Double longitude;

    @Column(name = "accuracy_m")
    public Double accuracyM;

    @Column(name = "http_status", nullable = false)
    public int httpStatus;

    @Column(name = "response", nullable = false, columnDefinition = "text")
    public String response;
}
