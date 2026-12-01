package br.com.boleia.core.domain.shipment;

import br.com.boleia.core.domain.shared.Ids;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class Shipment {

    private final UUID id;
    private final UUID companyId;
    private final UUID customerId;
    private final UUID originPlaceId;
    private final UUID destinationPlaceId;
    private final TrackingCode trackingCode;
    private final Instant expectedDeliveryAt;
    private final int packages;
    private final double weightKg;
    private final String invoiceNumber;
    private ShipmentStatus status;
    private final List<ShipmentEvent> events;

    private Shipment(
            UUID id,
            UUID companyId,
            UUID customerId,
            UUID originPlaceId,
            UUID destinationPlaceId,
            TrackingCode trackingCode,
            Instant expectedDeliveryAt,
            int packages,
            double weightKg,
            String invoiceNumber,
            ShipmentStatus status,
            List<ShipmentEvent> events
    ) {
        this.id = Objects.requireNonNull(id);
        this.companyId = Objects.requireNonNull(companyId);
        this.customerId = Objects.requireNonNull(customerId);
        this.originPlaceId = Objects.requireNonNull(originPlaceId);
        this.destinationPlaceId = Objects.requireNonNull(destinationPlaceId);
        this.trackingCode = Objects.requireNonNull(trackingCode);
        this.expectedDeliveryAt = expectedDeliveryAt;
        this.packages = packages;
        this.weightKg = weightKg;
        this.invoiceNumber = invoiceNumber;
        this.status = Objects.requireNonNull(status);
        this.events = new ArrayList<>(events);
    }

    public static Shipment create(
            UUID companyId,
            UUID customerId,
            UUID originPlaceId,
            UUID destinationPlaceId,
            Instant expectedDeliveryAt,
            int packages,
            double weightKg,
            String invoiceNumber,
            String actor
    ) {
        if (packages <= 0) {
            throw new IllegalArgumentException("Quantidade de volumes deve ser positiva");
        }
        if (weightKg < 0) {
            throw new IllegalArgumentException("Peso não pode ser negativo");
        }
        ShipmentEvent initialEvent = ShipmentEvent.create(
                null,
                ShipmentStatus.CRIADA,
                actor,
                "Entrega criada",
                Instant.now()
        );
        return new Shipment(
                Ids.newId(),
                companyId,
                customerId,
                originPlaceId,
                destinationPlaceId,
                TrackingCode.generate(),
                expectedDeliveryAt,
                packages,
                weightKg,
                invoiceNumber,
                ShipmentStatus.CRIADA,
                List.of(initialEvent)
        );
    }

    public static Shipment reconstitute(
            UUID id,
            UUID companyId,
            UUID customerId,
            UUID originPlaceId,
            UUID destinationPlaceId,
            TrackingCode trackingCode,
            Instant expectedDeliveryAt,
            int packages,
            double weightKg,
            String invoiceNumber,
            ShipmentStatus status,
            List<ShipmentEvent> events
    ) {
        return new Shipment(
                id,
                companyId,
                customerId,
                originPlaceId,
                destinationPlaceId,
                trackingCode,
                expectedDeliveryAt,
                packages,
                weightKg,
                invoiceNumber,
                status,
                events
        );
    }

    public void markCollected(String actor, Instant occurredAt) {
        if (this.status != ShipmentStatus.CRIADA) {
            throw new InvalidShipmentTransitionException(this.status, ShipmentStatus.COLETADA);
        }
        transitionTo(ShipmentStatus.COLETADA, actor, "Carga coletada", occurredAt);
    }

    public void startRoute(String actor, Instant occurredAt) {
        if (this.status != ShipmentStatus.CRIADA
                && this.status != ShipmentStatus.COLETADA
                && this.status != ShipmentStatus.OCORRENCIA) {
            throw new InvalidShipmentTransitionException(this.status, ShipmentStatus.EM_ROTA);
        }
        transitionTo(ShipmentStatus.EM_ROTA, actor, "Entrega em rota", occurredAt);
    }

    public void markDelivered(String actor, String note, Instant occurredAt) {
        if (this.status != ShipmentStatus.EM_ROTA) {
            throw new InvalidShipmentTransitionException(this.status, ShipmentStatus.ENTREGUE);
        }
        transitionTo(ShipmentStatus.ENTREGUE, actor, note, occurredAt);
    }

    public void registerOccurrence(String actor, String reason, Instant occurredAt) {
        if (this.status != ShipmentStatus.EM_ROTA) {
            throw new InvalidShipmentTransitionException(this.status, ShipmentStatus.OCORRENCIA);
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Motivo da ocorrência é obrigatório");
        }
        transitionTo(ShipmentStatus.OCORRENCIA, actor, reason, occurredAt);
    }

    public void reopenByOperator(String operator, String reason, Instant occurredAt) {
        if (this.status != ShipmentStatus.ENTREGUE) {
            throw new InvalidShipmentTransitionException(this.status, ShipmentStatus.EM_ROTA);
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Motivo de reabertura é obrigatório");
        }
        transitionTo(ShipmentStatus.EM_ROTA, operator, "Reaberta: " + reason, occurredAt);
    }

    private void transitionTo(ShipmentStatus next, String actor, String note, Instant occurredAt) {
        ShipmentStatus previous = this.status;
        this.status = next;
        this.events.add(ShipmentEvent.create(previous, next, actor, note, occurredAt));
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getOriginPlaceId() {
        return originPlaceId;
    }

    public UUID getDestinationPlaceId() {
        return destinationPlaceId;
    }

    public TrackingCode getTrackingCode() {
        return trackingCode;
    }

    public Instant getExpectedDeliveryAt() {
        return expectedDeliveryAt;
    }

    public int getPackages() {
        return packages;
    }

    public double getWeightKg() {
        return weightKg;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public ShipmentStatus getStatus() {
        return status;
    }

    public List<ShipmentEvent> getEvents() {
        return Collections.unmodifiableList(events);
    }
}
