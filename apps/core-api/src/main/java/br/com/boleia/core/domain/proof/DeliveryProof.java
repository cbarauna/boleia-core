package br.com.boleia.core.domain.proof;

import br.com.boleia.core.domain.shared.DomainValidationException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Comprovante de uma parada (foto do canhoto ou assinatura). O arquivo fica no S3, na chave
 * {@code objectKey}; aqui ficam só os metadados. O id é gerado no aparelho (idempotência).
 */
public record DeliveryProof(
        UUID id,
        UUID tripId,
        UUID stopId,
        UUID shipmentId,
        UUID driverId,
        ProofKind kind,
        String contentType,
        long sizeBytes,
        String objectKey,
        ProofStatus status,
        Instant capturedAt,
        Instant requestedAt,
        Instant uploadedAt
) {

    public DeliveryProof {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(tripId, "tripId");
        Objects.requireNonNull(stopId, "stopId");
        Objects.requireNonNull(shipmentId, "shipmentId");
        Objects.requireNonNull(driverId, "driverId");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(objectKey, "objectKey");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(capturedAt, "capturedAt");
        Objects.requireNonNull(requestedAt, "requestedAt");
    }

    /** Novo comprovante pendente, com as regras de formato e tamanho do tipo. */
    public static DeliveryProof request(UUID id, UUID companyId, UUID tripId, UUID stopId, UUID shipmentId,
                                        UUID driverId, ProofKind kind, String contentType, long sizeBytes,
                                        Instant capturedAt, Instant now) {
        if (!kind.accepts(contentType)) {
            throw new DomainValidationException("Formato " + contentType + " não aceito para " + kind
                    + ". Aceitos: " + String.join(", ", kind.contentTypes().stream().sorted().toList()));
        }
        if (sizeBytes <= 0 || sizeBytes > kind.maxBytes()) {
            throw new DomainValidationException("Arquivo de " + kind + " deve ter até " + kind.maxBytes() / 1024 + " KB");
        }
        // Sem dado pessoal na chave: só ids. A empresa na frente permite apagar tudo de uma empresa.
        String key = "comprovantes/" + companyId + "/" + tripId + "/" + id + extension(contentType);
        return new DeliveryProof(id, tripId, stopId, shipmentId, driverId, kind, contentType, sizeBytes, key,
                ProofStatus.PENDENTE, capturedAt, now, null);
    }

    public DeliveryProof markUploaded(Instant now) {
        return new DeliveryProof(id, tripId, stopId, shipmentId, driverId, kind, contentType, sizeBytes, objectKey,
                ProofStatus.ENVIADO, capturedAt, requestedAt, now);
    }

    /** O mesmo pedido repetido (reenvio do aparelho) ou outro comprovante com o mesmo id? */
    public boolean sameRequest(UUID tripId, UUID stopId, ProofKind kind, String contentType, long sizeBytes) {
        return this.tripId.equals(tripId) && this.stopId.equals(stopId) && this.kind == kind
                && this.contentType.equals(contentType) && this.sizeBytes == sizeBytes;
    }

    private static String extension(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/webp" -> ".webp";
            case "image/png" -> ".png";
            default -> "";
        };
    }
}
