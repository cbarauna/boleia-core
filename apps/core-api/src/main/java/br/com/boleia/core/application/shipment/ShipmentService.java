package br.com.boleia.core.application.shipment;

import br.com.boleia.core.application.shared.InvalidReferenceException;
import br.com.boleia.core.domain.customer.CustomerRepository;
import br.com.boleia.core.domain.place.PlaceRepository;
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

    @Inject
    CustomerRepository customerRepository;

    @Inject
    PlaceRepository placeRepository;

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
        // As consultas já filtram pela empresa: um id de outra empresa conta como inexistente.
        // O banco confere de novo com chaves estrangeiras compostas (V3).
        if (!customerRepository.existsById(customerId)) {
            throw new InvalidReferenceException("Cliente não encontrado: " + customerId);
        }
        if (!placeRepository.existsById(originPlaceId)) {
            throw new InvalidReferenceException("Local de origem não encontrado: " + originPlaceId);
        }
        if (!placeRepository.existsById(destinationPlaceId)) {
            throw new InvalidReferenceException("Local de destino não encontrado: " + destinationPlaceId);
        }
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
