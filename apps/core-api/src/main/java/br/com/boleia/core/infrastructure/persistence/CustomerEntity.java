package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

@Entity
@Table(name = "customers", uniqueConstraints = {
        @UniqueConstraint(name = "uk_customers_company_id", columnNames = {"company_id", "id"}),
        @UniqueConstraint(name = "uk_customers_company_document", columnNames = {"company_id", "document"})
})
public class CustomerEntity {

    @Id
    public UUID id;

    @TenantId
    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @Column(name = "name", length = 160, nullable = false)
    public String name;

    @Column(name = "document", length = 14)
    public String document;

    @Column(name = "document_type", length = 4)
    public String documentType;

    @Column(name = "email", length = 254)
    public String email;

    @Column(name = "phone", length = 16)
    public String phone;
}
