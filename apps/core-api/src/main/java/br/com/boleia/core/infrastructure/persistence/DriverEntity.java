package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

@Entity
@Table(name = "drivers")
public class DriverEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @Column(name = "name", length = 120, nullable = false)
    public String name;

    @Column(name = "phone", length = 16, nullable = false)
    public String phone;

    @Column(name = "type", length = 10, nullable = false)
    public String type;
}
