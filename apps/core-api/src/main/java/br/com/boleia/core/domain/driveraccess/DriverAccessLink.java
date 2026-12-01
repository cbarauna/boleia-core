package br.com.boleia.core.domain.driveraccess;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

import br.com.boleia.core.domain.shared.Ids;

/**
 * Link de acesso do motorista a uma viagem (ADR-006).
 *
 * <p>O código vai na URL enviada por WhatsApp e só aparece uma vez, na criação. O banco guarda
 * o SHA-256 dele: quem lê o banco não consegue montar o link. SHA-256 sem sal basta aqui porque
 * o código tem 256 bits aleatórios (não é uma senha escolhida por pessoa).
 */
public record DriverAccessLink(
        UUID id,
        UUID companyId,
        UUID tripId,
        String codeHash,
        Instant expiresAt,
        Instant revokedAt,
        Instant createdAt
) {

    private static final SecureRandom RANDOM = new SecureRandom();

    public DriverAccessLink {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(companyId, "companyId");
        Objects.requireNonNull(tripId, "tripId");
        Objects.requireNonNull(codeHash, "codeHash");
        Objects.requireNonNull(expiresAt, "expiresAt");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    /** Novo link, válido até o fim do dia seguinte no fuso da operação. */
    public static Issued issue(UUID companyId, UUID tripId, Instant now, ZoneId zone) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = now.atZone(zone).toLocalDate().plusDays(2).atStartOfDay(zone).toInstant();
        DriverAccessLink link = new DriverAccessLink(Ids.newId(), companyId, tripId, hash(code), expiresAt, null, now);
        return new Issued(link, code);
    }

    public boolean isActive(Instant now) {
        return revokedAt == null && now.isBefore(expiresAt);
    }

    public DriverAccessLink revoke(Instant now) {
        return revokedAt != null ? this : new DriverAccessLink(id, companyId, tripId, codeHash, expiresAt, now, createdAt);
    }

    public static String hash(String code) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** O link e o código em texto, que só existe neste momento. */
    public record Issued(DriverAccessLink link, String code) {
    }
}
