package br.com.boleia.core.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Sem @TenantId de propósito: veja UserRepository. */
@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    public UUID id;

    @Column(name = "company_id", nullable = false)
    public UUID companyId;

    @Column(name = "name", length = 120, nullable = false)
    public String name;

    @Column(name = "email", length = 254, nullable = false, unique = true)
    public String email;

    @Column(name = "password_hash", length = 100, nullable = false)
    public String passwordHash;

    @Column(name = "role", length = 20, nullable = false)
    public String role;

    @Column(name = "created_at", nullable = false)
    public Instant createdAt;
}
