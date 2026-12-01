package br.com.boleia.core.application.driveraction;

import br.com.boleia.core.domain.trip.DriverActionType;

import java.time.Instant;
import java.util.UUID;

/**
 * Uma ação do motorista, como saiu do aparelho. actionId é a Idempotency-Key.
 * Empresa, viagem, motorista e link vêm do token, nunca do corpo.
 */
public record DriverActionCommand(
        UUID actionId,
        UUID tripId,
        UUID driverId,
        UUID linkId,
        UUID stopId,
        DriverActionType type,
        Instant occurredAt,
        String note,
        String receiverName,
        Double latitude,
        Double longitude,
        Double accuracy
) {
}
