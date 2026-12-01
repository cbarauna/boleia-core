package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "companies")
public class CompanyEntity {

    @Id
    public UUID id;

    @Column(name = "name", length = 120, nullable = false)
    public String name;

    @Column(name = "plan", length = 20, nullable = false)
    public String plan;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt;
}
