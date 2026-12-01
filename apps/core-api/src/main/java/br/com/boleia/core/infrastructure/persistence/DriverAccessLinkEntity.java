package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Sem @TenantId de propósito: veja DriverAccessLinkRepository. */
@Entity
@Table(name = "driver_access_links")
public class DriverAccessLinkEntity {

    @Id
    public UUID id;

    @Column(name = "company_id", length = 36, nullable = false)
    public String companyId;

    @Column(name = "trip_id", nullable = false)
    public UUID tripId;

    @Column(name = "code_hash", length = 64, nullable = false, unique = true)
    public String codeHash;

    @Column(name = "expires_at", nullable = false)
    public Instant expiresAt;

    @Column(name = "revoked_at")
    public Instant revokedAt;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt;
}
