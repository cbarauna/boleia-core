package br.com.boleia.core.domain.shipment;

import br.com.boleia.core.domain.shared.Ids;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record ShipmentEvent(
        UUID id,
        ShipmentStatus previousStatus,
        ShipmentStatus newStatus,
        String actor,
        String note,
        Instant occurredAt
) {
    public ShipmentEvent {
        Objects.requireNonNull(id, "id obrigatório");
        Objects.requireNonNull(newStatus, "newStatus obrigatório");
        Objects.requireNonNull(actor, "actor obrigatório");
        Objects.requireNonNull(occurredAt, "occurredAt obrigatório");
    }

    public static ShipmentEvent create(
            ShipmentStatus previousStatus,
            ShipmentStatus newStatus,
            String actor,
            String note,
            Instant occurredAt
    ) {
        return new ShipmentEvent(Ids.newId(), previousStatus, newStatus, actor, note, occurredAt);
    }
}
