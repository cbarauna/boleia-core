package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.proof.DeliveryProof;
import br.com.boleia.core.domain.proof.DeliveryProofRepository;
import br.com.boleia.core.domain.proof.ProofKind;
import br.com.boleia.core.domain.proof.ProofStatus;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanacheDeliveryProofRepository implements DeliveryProofRepository {

    @Inject
    DeliveryProofEntityPanacheRepo panacheRepo;

    @Inject
    TenantContext tenantContext;

    @Override
    public Optional<DeliveryProof> findById(UUID id) {
        return panacheRepo.find("id", id).firstResultOptional().map(PanacheDeliveryProofRepository::toDomain);
    }

    @Override
    public long countByStop(UUID stopId) {
        return panacheRepo.count("stopId", stopId);
    }

    @Override
    public List<DeliveryProof> findUploadedByShipment(UUID shipmentId) {
        return panacheRepo.find("shipmentId = ?1 and status = ?2", Sort.by("capturedAt"),
                        shipmentId, ProofStatus.ENVIADO.name())
                .stream().map(PanacheDeliveryProofRepository::toDomain).toList();
    }

    @Override
    public void save(DeliveryProof p) {
        DeliveryProofEntity e = panacheRepo.find("id", p.id()).firstResultOptional().orElseGet(DeliveryProofEntity::new);
        boolean isNew = e.id == null;
        e.id = p.id();
        e.companyId = tenantContext.requireCurrentTenant().toString();
        e.tripId = p.tripId();
        e.stopId = p.stopId();
        e.shipmentId = p.shipmentId();
        e.driverId = p.driverId();
        e.kind = p.kind().name();
        e.contentType = p.contentType();
        e.sizeBytes = p.sizeBytes();
        e.objectKey = p.objectKey();
        e.status = p.status().name();
        e.capturedAt = p.capturedAt();
        e.requestedAt = p.requestedAt();
        e.uploadedAt = p.uploadedAt();
        if (isNew) {
            panacheRepo.persist(e);
        }
    }

    private static DeliveryProof toDomain(DeliveryProofEntity e) {
        return new DeliveryProof(e.id, e.tripId, e.stopId, e.shipmentId, e.driverId, ProofKind.valueOf(e.kind),
                e.contentType, e.sizeBytes, e.objectKey, ProofStatus.valueOf(e.status), e.capturedAt,
                e.requestedAt, e.uploadedAt);
    }
}
