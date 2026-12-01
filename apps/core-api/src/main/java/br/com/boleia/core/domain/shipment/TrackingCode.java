package br.com.boleia.core.domain.shipment;

import java.security.SecureRandom;
import java.util.Objects;

public record TrackingCode(String value) {

    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int CODE_LENGTH = 10;

    public TrackingCode {
        Objects.requireNonNull(value, "TrackingCode não pode ser nulo");
        if (!value.startsWith("BOL-") || value.length() < 10) {
            throw new IllegalArgumentException("Código de rastreio inválido: " + value);
        }
    }

    public static TrackingCode generate() {
        StringBuilder sb = new StringBuilder("BOL-");
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return new TrackingCode(sb.toString());
    }
}
