package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

@Entity
@Table(name = "vehicles", uniqueConstraints =
        @UniqueConstraint(name = "uk_vehicles_company_plate", columnNames = {"company_id", "plate"}))
public class VehicleEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @Column(name = "plate", length = 7, nullable = false)
    public String plate;

    @Column(name = "type", length = 20, nullable = false)
    public String type;
}
