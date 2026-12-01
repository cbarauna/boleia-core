package br.com.boleia.core.application.shipment;

import br.com.boleia.core.domain.shipment.Shipment;
import br.com.boleia.core.domain.shipment.ShipmentRepository;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class ShipmentService {

    @Inject
    ShipmentRepository shipmentRepository;

    @Inject
    TenantContext tenantContext;

    @Transactional
    public Shipment create(
            UUID customerId,
            UUID originPlaceId,
            UUID destinationPlaceId,
            Instant expectedDeliveryAt,
            int packages,
            double weightKg,
            String invoiceNumber,
            String actor
    ) {
        UUID companyId = tenantContext.requireCurrentTenant();
        Shipment shipment = Shipment.create(
                companyId,
                customerId,
                originPlaceId,
                destinationPlaceId,
                expectedDeliveryAt,
                packages,
                weightKg,
                invoiceNumber,
                actor
        );
        shipmentRepository.save(shipment);
        return shipment;
    }

    @Transactional
    public List<Shipment> list() {
        return shipmentRepository.findAll();
    }

    @Transactional
    public Optional<Shipment> findById(UUID id) {
        return shipmentRepository.findById(id);
    }
}
