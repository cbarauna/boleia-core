package br.com.boleia.core.domain.trip;

import java.util.Objects;
import java.util.UUID;

/** Parada da viagem: uma entrega, o tipo (coleta ou entrega) e a posição na rota (1, 2, 3...). */
public record TripStop(UUID id, UUID shipmentId, StopType type, int sequence, StopStatus status) {

    public TripStop {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(shipmentId, "shipmentId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(status, "status");
    }

    /** O que o operador informa ao montar a rota; a ordem da lista é a ordem das paradas. */
    public record Spec(UUID shipmentId, StopType type) {
    }
}
