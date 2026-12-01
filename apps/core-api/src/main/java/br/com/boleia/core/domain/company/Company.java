package br.com.boleia.core.domain.company;

import br.com.boleia.core.domain.shared.Ids;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Transportadora cliente: o tenant. O id é o company_id de todos os dados dela. */
public record Company(UUID id, String name, Plan plan, Instant createdAt) {

    public Company {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(plan, "plan");
        Objects.requireNonNull(createdAt, "createdAt");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Nome da empresa é obrigatório");
        }
        name = name.strip();
    }

    /** Nova empresa começa no plano grátis. */
    public static Company create(String name, Instant now) {
        return new Company(Ids.newId(), name, Plan.GRATIS, now);
    }
}
