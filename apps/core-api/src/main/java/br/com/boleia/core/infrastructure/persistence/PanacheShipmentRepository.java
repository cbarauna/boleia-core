package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.shipment.Shipment;
import br.com.boleia.core.domain.shipment.ShipmentEvent;
import br.com.boleia.core.domain.shipment.ShipmentRepository;
import br.com.boleia.core.domain.shipment.ShipmentStatus;
import br.com.boleia.core.domain.shipment.TrackingCode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanacheShipmentRepository implements ShipmentRepository {

    @Inject
    ShipmentEntityPanacheRepo panacheRepo;

    @Override
    public void save(Shipment shipment) {
        ShipmentEntity entity = panacheRepo.find("id", shipment.getId()).firstResultOptional()
                .orElseGet(ShipmentEntity::new);
        entity.id = shipment.getId();
        entity.companyId = shipment.getCompanyId().toString();
        entity.customerId = shipment.getCustomerId();
        entity.originPlaceId = shipment.getOriginPlaceId();
        entity.destinationPlaceId = shipment.getDestinationPlaceId();
        entity.trackingCode = shipment.getTrackingCode().value();
        entity.expectedDeliveryAt = shipment.getExpectedDeliveryAt();
        entity.packages = shipment.getPackages();
        entity.weightKg = shipment.getWeightKg();
        entity.invoiceNumber = shipment.getInvoiceNumber();
        entity.status = shipment.getStatus().name();

        // O histórico só cresce: acrescenta os eventos novos e mantém os que já estão gravados.
        // (Recriar a lista com objetos novos de mesmo id quebraria ao atualizar uma entrega existente.)
        java.util.Set<UUID> saved = new java.util.HashSet<>();
        entity.events.forEach(ev -> saved.add(ev.id));
        for (ShipmentEvent event : shipment.getEvents()) {
            if (saved.contains(event.id())) {
                continue;
            }
            ShipmentEventEntity ev = new ShipmentEventEntity();
            ev.id = event.id();
            ev.companyId = shipment.getCompanyId().toString();
            ev.shipment = entity;
            ev.previousStatus = event.previousStatus() != null ? event.previousStatus().name() : null;
            ev.newStatus = event.newStatus().name();
            ev.actor = event.actor();
            ev.note = event.note();
            ev.occurredAt = event.occurredAt();
            entity.events.add(ev);
        }
        panacheRepo.persist(entity);
    }

    @Override
    public Optional<Shipment> findById(UUID id) {
        return panacheRepo.find("id", id).firstResultOptional().map(this::toDomain);
    }

    @Override
    public List<Shipment> findAll() {
        return panacheRepo.listAll().stream().map(this::toDomain).toList();
    }

    private Shipment toDomain(ShipmentEntity entity) {
        List<ShipmentEvent> domainEvents = entity.events.stream()
                .map(ev -> new ShipmentEvent(
                        ev.id,
                        ev.previousStatus != null ? ShipmentStatus.valueOf(ev.previousStatus) : null,
                        ShipmentStatus.valueOf(ev.newStatus),
                        ev.actor,
                        ev.note,
                        ev.occurredAt
                ))
                .toList();

        return Shipment.reconstitute(
                entity.id,
                UUID.fromString(entity.companyId),
                entity.customerId,
                entity.originPlaceId,
                entity.destinationPlaceId,
                new TrackingCode(entity.trackingCode),
                entity.expectedDeliveryAt,
                entity.packages,
                entity.weightKg,
                entity.invoiceNumber,
                ShipmentStatus.valueOf(entity.status),
                domainEvents
        );
    }
}
