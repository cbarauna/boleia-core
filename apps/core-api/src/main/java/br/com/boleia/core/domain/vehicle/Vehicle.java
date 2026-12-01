package br.com.boleia.core.domain.vehicle;

import br.com.boleia.core.domain.shared.DomainValidationException;
import br.com.boleia.core.domain.shared.Ids;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Veículo. A placa é única dentro da empresa. */
public record Vehicle(UUID id, UUID companyId, String plate, VehicleType type) {

    public Vehicle {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(companyId, "companyId");
        plate = normalizePlate(plate);
        if (type == null) {
            throw new DomainValidationException("Tipo do veículo é obrigatório");
        }
    }

    public static Vehicle create(UUID companyId, String plate, VehicleType type) {
        return new Vehicle(Ids.newId(), companyId, plate, type);
    }

    public Vehicle update(String plate, VehicleType type) {
        return new Vehicle(id, companyId, plate, type);
    }

    /** Aceita o padrão antigo (ABC1234) e o Mercosul (ABC1D23), com ou sem hífen. */
    public static String normalizePlate(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainValidationException("Placa é obrigatória");
        }
        String plate = raw.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        if (!plate.matches("[A-Z]{3}\\d[A-Z0-9]\\d{2}")) {
            throw new DomainValidationException("Placa inválida: use ABC1234 ou ABC1D23");
        }
        return plate;
    }
}
