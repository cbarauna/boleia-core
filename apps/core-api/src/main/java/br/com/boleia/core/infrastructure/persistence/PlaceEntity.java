package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

@Entity
@Table(name = "places", uniqueConstraints = {
        @UniqueConstraint(name = "uk_places_company_id", columnNames = {"company_id", "id"})
})
public class PlaceEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @Column(name = "label", length = 120)
    public String label;

    @Column(name = "zip_code", length = 8, nullable = false)
    public String zipCode;

    @Column(name = "street", length = 160, nullable = false)
    public String street;

    @Column(name = "number", length = 20, nullable = false)
    public String number;

    @Column(name = "complement", length = 120)
    public String complement;

    @Column(name = "district", length = 120)
    public String district;

    @Column(name = "city", length = 120, nullable = false)
    public String city;

    @Column(name = "state", length = 2, nullable = false)
    public String state;

    @Column(name = "latitude")
    public Double latitude;

    @Column(name = "longitude")
    public Double longitude;
}
