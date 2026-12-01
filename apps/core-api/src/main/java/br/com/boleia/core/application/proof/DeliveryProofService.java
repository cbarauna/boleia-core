package br.com.boleia.core.application.proof;

import br.com.boleia.core.application.shared.ConflictException;
import br.com.boleia.core.application.shared.InvalidReferenceException;
import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.proof.DeliveryProof;
import br.com.boleia.core.domain.proof.DeliveryProofRepository;
import br.com.boleia.core.domain.proof.ProofKind;
import br.com.boleia.core.domain.proof.ProofStatus;
import br.com.boleia.core.domain.shipment.ShipmentRepository;
import br.com.boleia.core.domain.trip.Trip;
import br.com.boleia.core.domain.trip.TripRepository;
import br.com.boleia.core.domain.trip.TripStop;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Comprovantes da parada (ADR-019): o aparelho pede uma URL assinada, envia o arquivo direto ao
 * bucket e confirma. O core-api nunca recebe o arquivo; na confirmação ele confere no bucket se o
 * objeto existe com o tamanho e o tipo declarados.
 *
 * <p>O comprovante é independente da ação de baixa: a baixa (texto, poucos bytes) sai primeiro e o
 * escritório já vê a entrega; a foto vai quando o sinal deixar, mesmo depois da viagem finalizada.
 */
@ApplicationScoped
public class DeliveryProofService {

    /** Por parada: algumas fotos (canhoto, volume, local) e a assinatura, refeita se preciso. */
    static final int MAX_PROOFS_PER_STOP = 6;
    private static final Duration UPLOAD_URL_TTL = Duration.ofMinutes(10);
    private static final Duration DOWNLOAD_URL_TTL = Duration.ofMinutes(5);
    private static final Duration MAX_CLOCK_SKEW = Duration.ofMinutes(5);

    @Inject
    DeliveryProofRepository proofRepository;

    @Inject
    TripRepository tripRepository;

    @Inject
    ShipmentRepository shipmentRepository;

    @Inject
    ProofStorage storage;

    @Inject
    TenantContext tenantContext;

    public record UploadRequest(UUID proofId, UUID tripId, UUID stopId, UUID driverId, ProofKind kind,
                                String contentType, long sizeBytes, Instant capturedAt) {
    }

    /** Resposta ao aparelho: a URL para enviar, ou nenhuma se o arquivo já foi confirmado. */
    public record UploadTicket(UUID proofId, ProofStatus status, ProofStorage.PresignedRequest upload) {
    }

    public record ProofView(UUID id, UUID stopId, ProofKind kind, String contentType, long sizeBytes,
                            Instant capturedAt, Instant uploadedAt, ProofStorage.PresignedRequest download) {
    }

    @Transactional
    public UploadTicket requestUpload(UploadRequest r) {
        UUID companyId = tenantContext.requireCurrentTenant();
        // Trava a viagem: dois pedidos simultâneos não passam juntos do limite por parada.
        Trip trip = tripRepository.findByIdForUpdate(r.tripId())
                .orElseThrow(() -> new ResourceNotFoundException("Viagem não encontrada"));
        TripStop stop = trip.findStop(r.stopId())
                .orElseThrow(() -> new InvalidReferenceException("Parada não pertence a esta viagem"));

        var existing = proofRepository.findById(r.proofId());
        if (existing.isPresent()) {
            DeliveryProof proof = existing.get();
            if (!proof.sameRequest(r.tripId(), r.stopId(), r.kind(), r.contentType(), r.sizeBytes())) {
                throw new ConflictException("Este id já foi usado em outro comprovante");
            }
            if (proof.status() == ProofStatus.ENVIADO) {
                return new UploadTicket(proof.id(), proof.status(), null);
            }
            // Pendente: a URL anterior pode ter vencido sem sinal. Assina de novo.
            return new UploadTicket(proof.id(), proof.status(),
                    storage.presignUpload(proof.objectKey(), proof.contentType(), proof.sizeBytes(), UPLOAD_URL_TTL));
        }

        if (proofRepository.countByStop(stop.id()) >= MAX_PROOFS_PER_STOP) {
            throw new ConflictException("Limite de " + MAX_PROOFS_PER_STOP + " comprovantes por parada");
        }
        Instant now = Instant.now();
        Instant capturedAt = r.capturedAt() == null || r.capturedAt().isAfter(now.plus(MAX_CLOCK_SKEW))
                ? now : r.capturedAt();
        DeliveryProof proof = DeliveryProof.request(r.proofId(), companyId, trip.getId(), stop.id(),
                stop.shipmentId(), r.driverId(), r.kind(), r.contentType(), r.sizeBytes(), capturedAt, now);
        proofRepository.save(proof);
        return new UploadTicket(proof.id(), proof.status(),
                storage.presignUpload(proof.objectKey(), proof.contentType(), proof.sizeBytes(), UPLOAD_URL_TTL));
    }

    /**
     * Confirma o envio: o objeto tem de estar no bucket com o tamanho e o tipo declarados.
     * Arquivo ausente: 409 (o aparelho pede outra URL e envia de novo). Arquivo diferente do
     * declarado: apagado do bucket e 409, para o aparelho reenviar o arquivo certo.
     */
    @Transactional
    public DeliveryProof complete(UUID tripId, UUID proofId) {
        DeliveryProof proof = proofRepository.findById(proofId)
                .filter(p -> p.tripId().equals(tripId))
                .orElseThrow(() -> new ResourceNotFoundException("Comprovante não encontrado"));
        if (proof.status() == ProofStatus.ENVIADO) {
            return proof;
        }
        var stored = storage.head(proof.objectKey())
                .orElseThrow(() -> new ConflictException("O arquivo ainda não chegou ao armazenamento. Envie de novo."));
        if (stored.sizeBytes() != proof.sizeBytes() || !proof.contentType().equals(stored.contentType())) {
            storage.delete(proof.objectKey());
            throw new ConflictException("O arquivo enviado não confere com o declarado. Envie de novo.");
        }
        DeliveryProof uploaded = proof.markUploaded(Instant.now());
        proofRepository.save(uploaded);
        return uploaded;
    }

    /** Comprovantes confirmados da entrega, com links de 5 minutos para o escritório ver. */
    @Transactional
    public List<ProofView> listForShipment(UUID shipmentId) {
        shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Entrega não encontrada"));
        return proofRepository.findUploadedByShipment(shipmentId).stream()
                .map(p -> new ProofView(p.id(), p.stopId(), p.kind(), p.contentType(), p.sizeBytes(),
                        p.capturedAt(), p.uploadedAt(), storage.presignDownload(p.objectKey(), DOWNLOAD_URL_TTL)))
                .toList();
    }
}
