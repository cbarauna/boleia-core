package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.application.driveraction.DriverActionCommand;
import br.com.boleia.core.application.driveraction.DriverActionResult;
import br.com.boleia.core.application.driveraction.DriverActionStore;
import br.com.boleia.core.domain.trip.DriverActionType;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanacheDriverActionStore implements DriverActionStore {

    @Inject
    DriverActionEntityPanacheRepo panacheRepo;

    @Inject
    ObjectMapper objectMapper;

    @Override
    public Optional<StoredAction> find(UUID actionId) {
        return panacheRepo.find("id", actionId).firstResultOptional()
                .map(e -> new StoredAction(e.stopId, DriverActionType.valueOf(e.type), read(e.response)));
    }

    @Override
    public void save(DriverActionCommand c, UUID companyId, Instant receivedAt, DriverActionResult result) {
        DriverActionEntity e = new DriverActionEntity();
        e.id = c.actionId();
        e.companyId = companyId.toString();
        e.tripId = c.tripId();
        e.stopId = c.stopId();
        e.driverId = c.driverId();
        e.linkId = c.linkId();
        e.type = c.type().name();
        e.note = c.note();
        e.receiverName = c.receiverName();
        e.occurredAt = c.occurredAt() == null ? receivedAt : c.occurredAt();
        e.receivedAt = receivedAt;
        e.latitude = c.latitude();
        e.longitude = c.longitude();
        e.accuracyM = c.accuracy();
        e.httpStatus = result.httpStatus();
        e.response = write(result);
        panacheRepo.persist(e);
    }

    private String write(DriverActionResult result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private DriverActionResult read(String json) {
        try {
            return objectMapper.readValue(json, DriverActionResult.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
