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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "trips")
public class TripEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @Column(name = "driver_id", nullable = false)
    public UUID driverId;

    @Column(name = "vehicle_id")
    public UUID vehicleId;

    @Column(name = "planned_date", nullable = false)
    public LocalDate plannedDate;

    @Column(name = "status", length = 16, nullable = false)
    public String status;

    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("sequence ASC")
    public List<TripStopEntity> stops = new ArrayList<>();
}
