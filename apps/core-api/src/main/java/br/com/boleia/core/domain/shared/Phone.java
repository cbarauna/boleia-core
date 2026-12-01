package br.com.boleia.core.domain.shared;

/** Telefone brasileiro só com dígitos (e o + do código do país, se houver). */
public final class Phone {

    private Phone() {
    }

    public static String normalize(String raw) {
        String phone = raw.replaceAll("[^0-9+]", "");
        if (!phone.matches("\\+?\\d{10,13}")) {
            throw new DomainValidationException("Telefone deve ter DDD e número (10 a 13 dígitos)");
        }
        return phone;
    }
}
