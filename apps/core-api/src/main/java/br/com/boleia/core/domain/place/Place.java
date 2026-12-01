package br.com.boleia.core.domain.place;

import br.com.boleia.core.domain.shared.DomainValidationException;
import br.com.boleia.core.domain.shared.Ids;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Endereço de coleta ou entrega. Latitude e longitude são opcionais: virão da geocodificação
 * ou da primeira baixa do motorista no local.
 */
public record Place(
        UUID id,
        UUID companyId,
        String label,
        String zipCode,
        String street,
        String number,
        String complement,
        String district,
        String city,
        State state,
        Double latitude,
        Double longitude
) {

    public Place {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(companyId, "companyId");
        label = blankToNull(label);
        zipCode = zipCode == null ? null : zipCode.replaceAll("\\D", "");
        if (zipCode == null || !zipCode.matches("\\d{8}")) {
            throw new DomainValidationException("CEP deve ter 8 dígitos");
        }
        street = required(street, "Logradouro é obrigatório");
        number = blankToNull(number);
        if (number == null) {
            number = "S/N";
        }
        complement = blankToNull(complement);
        district = blankToNull(district);
        city = required(city, "Cidade é obrigatória");
        Objects.requireNonNull(state, "UF é obrigatória");
        if ((latitude == null) != (longitude == null)) {
            throw new DomainValidationException("Informe latitude e longitude juntas");
        }
        if (latitude != null && (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)) {
            throw new DomainValidationException("Coordenadas fora do intervalo válido");
        }
    }

    public static Place create(UUID companyId, String label, String zipCode, String street, String number,
                               String complement, String district, String city, String state,
                               Double latitude, Double longitude) {
        return new Place(Ids.newId(), companyId, label, zipCode, street, number, complement, district, city,
                parseState(state), latitude, longitude);
    }

    public Place update(String label, String zipCode, String street, String number, String complement,
                        String district, String city, String state, Double latitude, Double longitude) {
        return new Place(id, companyId, label, zipCode, street, number, complement, district, city,
                parseState(state), latitude, longitude);
    }

    public static State parseState(String state) {
        if (state == null || state.isBlank()) {
            throw new DomainValidationException("UF é obrigatória");
        }
        try {
            return State.valueOf(state.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new DomainValidationException("UF inválida: " + state);
        }
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException(message);
        }
        return value.strip();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
