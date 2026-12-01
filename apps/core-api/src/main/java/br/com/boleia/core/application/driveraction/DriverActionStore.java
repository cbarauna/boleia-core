package br.com.boleia.core.application.driveraction;

import br.com.boleia.core.domain.trip.DriverActionType;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Registro das ações do motorista e das respostas dadas (idempotência). */
public interface DriverActionStore {

    Optional<StoredAction> find(UUID actionId);

    void save(DriverActionCommand command, UUID companyId, Instant receivedAt, DriverActionResult result);

    record StoredAction(UUID stopId, DriverActionType type, DriverActionResult result) {
    }
}
