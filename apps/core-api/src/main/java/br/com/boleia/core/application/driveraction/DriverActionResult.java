package br.com.boleia.core.application.driveraction;

import java.util.UUID;

/**
 * Resposta de uma ação, guardada junto com ela para o reenvio devolver o mesmo resultado.
 *
 * @param outcome APLICADA, CONFLITO (o estado mudou no servidor: o motorista fala com o operador)
 *                ou INVALIDA (a ação não faz sentido e não vai passar se reenviada)
 */
public record DriverActionResult(
        UUID actionId,
        String outcome,
        String message,
        UUID stopId,
        String stopStatus,
        String shipmentStatus,
        String tripStatus,
        boolean replayed
) {

    public int httpStatus() {
        return switch (outcome) {
            case "APLICADA" -> 200;
            case "CONFLITO" -> 409;
            default -> 422;
        };
    }

    public DriverActionResult asReplay() {
        return new DriverActionResult(actionId, outcome, message, stopId, stopStatus, shipmentStatus, tripStatus, true);
    }
}
