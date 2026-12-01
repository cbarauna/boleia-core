package br.com.boleia.core.domain.user;

import br.com.boleia.core.domain.shared.Ids;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Usuário do escritório (dono ou operador). O motorista não é usuário: entra por link (ADR-006). */
public record User(
        UUID id,
        UUID companyId,
        String name,
        String email,
        String passwordHash,
        Role role,
        Instant createdAt
) {

    public User {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(companyId, "companyId");
        Objects.requireNonNull(passwordHash, "passwordHash");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(createdAt, "createdAt");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Nome é obrigatório");
        }
        name = name.strip();
        email = normalizeEmail(email);
    }

    public static User create(UUID companyId, String name, String email, String passwordHash, Role role, Instant now) {
        return new User(Ids.newId(), companyId, name, email, passwordHash, role, now);
    }

    public User withPasswordHash(String newHash) {
        return new User(id, companyId, name, email, newHash, role, createdAt);
    }

    /** E-mail é comparado sem diferenciar maiúsculas: guardamos sempre em minúsculas. */
    public static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("E-mail é obrigatório");
        }
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
