package br.com.boleia.core.domain.driver;

import br.com.boleia.core.domain.shared.DomainValidationException;
import br.com.boleia.core.domain.shared.Ids;
import br.com.boleia.core.domain.shared.Phone;

import java.util.Objects;
import java.util.UUID;

/** Motorista. Não tem conta: acessa cada viagem por link (ADR-006). */
public record Driver(UUID id, UUID companyId, String name, String phone, DriverType type) {

    public Driver {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(companyId, "companyId");
        if (name == null || name.isBlank()) {
            throw new DomainValidationException("Nome do motorista é obrigatório");
        }
        name = name.strip();
        if (phone == null || phone.isBlank()) {
            throw new DomainValidationException("Celular do motorista é obrigatório");
        }
        phone = Phone.normalize(phone);
        if (type == null) {
            throw new DomainValidationException("Tipo do motorista é obrigatório (PROPRIO ou AGREGADO)");
        }
    }

    public static Driver create(UUID companyId, String name, String phone, DriverType type) {
        return new Driver(Ids.newId(), companyId, name, phone, type);
    }

    public Driver update(String name, String phone, DriverType type) {
        return new Driver(id, companyId, name, phone, type);
    }
}
