package br.com.boleia.core.domain.proof;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Comprovantes da empresa atual (filtro de empresa do Hibernate, ADR-005). */
public interface DeliveryProofRepository {

    Optional<DeliveryProof> findById(UUID id);

    long countByStop(UUID stopId);

    List<DeliveryProof> findUploadedByShipment(UUID shipmentId);

    void save(DeliveryProof proof);
}
