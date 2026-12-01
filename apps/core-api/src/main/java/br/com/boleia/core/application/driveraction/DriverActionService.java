package br.com.boleia.core.application.driveraction;

import br.com.boleia.core.application.shared.ConflictException;
import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.shipment.Shipment;
import br.com.boleia.core.domain.shipment.ShipmentRepository;
import br.com.boleia.core.domain.shipment.ShipmentStatus;
import br.com.boleia.core.domain.trip.StopStatus;
import br.com.boleia.core.domain.trip.StopType;
import br.com.boleia.core.domain.trip.Trip;
import br.com.boleia.core.domain.trip.TripRepository;
import br.com.boleia.core.domain.trip.TripStatus;
import br.com.boleia.core.domain.trip.TripStop;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/**
 * Aplica as ações do motorista (ADR-007): iniciar parada, concluir (coleta ou entrega) e ocorrência.
 *
 * <ul>
 *   <li><b>Idempotência:</b> a resposta de cada ação fica guardada pela Idempotency-Key; o reenvio
 *       devolve a mesma resposta, inclusive um 409.</li>
 *   <li><b>Conflito:</b> se o estado no servidor não permite a ação (o operador mudou algo enquanto o
 *       motorista estava sem sinal), a resposta é CONFLITO (409), guardada como as outras.</li>
 *   <li><b>Início da viagem:</b> a primeira ação inicia a viagem e põe em rota as entregas que não
 *       dependem de coleta nesta viagem. Vale mesmo se a ação em si der conflito: o motorista já
 *       está rodando.</li>
 *   <li>As ações da mesma viagem são serializadas por uma trava na linha da viagem.</li>
 * </ul>
 */
@ApplicationScoped
public class DriverActionService {

    /** Relógio do aparelho adiantado mais que isso é ignorado (vale o horário do servidor). */
    private static final Duration MAX_CLOCK_SKEW = Duration.ofMinutes(5);

    @Inject
    TripRepository tripRepository;

    @Inject
    ShipmentRepository shipmentRepository;

    @Inject
    DriverActionStore store;

    @Inject
    TenantContext tenantContext;

    @Transactional
    public DriverActionResult handle(DriverActionCommand command) {
        UUID companyId = tenantContext.requireCurrentTenant();
        Trip trip = tripRepository.findByIdForUpdate(command.tripId())
                .orElseThrow(() -> new ResourceNotFoundException("Viagem não encontrada"));

        Optional<DriverActionStore.StoredAction> previous = store.find(command.actionId());
        if (previous.isPresent()) {
            DriverActionStore.StoredAction stored = previous.get();
            if (!stored.stopId().equals(command.stopId()) || stored.type() != command.type()) {
                throw new ConflictException("Esta Idempotency-Key já foi usada em outra ação");
            }
            return stored.result().asReplay();
        }

        Instant now = Instant.now();
        DriverActionResult result = apply(trip, command, effectiveTime(command.occurredAt(), now));
        store.save(command, companyId, now, result);
        return result;
    }

    private DriverActionResult apply(Trip trip, DriverActionCommand c, Instant at) {
        Optional<TripStop> found = trip.findStop(c.stopId());
        if (found.isEmpty()) {
            return result(c, "INVALIDA", "Parada não pertence a esta viagem", null, null, trip);
        }
        if (trip.getStatus() == TripStatus.FINALIZADA) {
            return result(c, "CONFLITO", "A viagem já foi finalizada", found.get(), null, trip);
        }
        String actor = "motorista:" + c.driverId();
        if (trip.getStatus() == TripStatus.PLANEJADA) {
            startTrip(trip, actor, at);
        }

        TripStop stop = trip.findStop(c.stopId()).orElseThrow();
        Shipment shipment = shipmentRepository.findById(stop.shipmentId()).orElseThrow();

        switch (c.type()) {
            case INICIAR -> {
                return result(c, "APLICADA", "Parada iniciada", stop, shipment, trip);
            }
            case CONCLUIR -> {
                if (stop.status() != StopStatus.PENDENTE) {
                    return conflict(c, "A parada já foi registrada como " + stop.status(), stop, shipment, trip);
                }
                if (stop.type() == StopType.COLETA) {
                    if (shipment.getStatus() != ShipmentStatus.CRIADA) {
                        return conflict(c, statusConflict(shipment), stop, shipment, trip);
                    }
                    shipment.markCollected(actor, at);
                    if (trip.hasDelivery(shipment.getId())) {
                        shipment.startRoute(actor, at);
                    }
                } else {
                    if (shipment.getStatus() != ShipmentStatus.EM_ROTA) {
                        return conflict(c, statusConflict(shipment), stop, shipment, trip);
                    }
                    String receiver = c.receiverName() == null || c.receiverName().isBlank()
                            ? "Entregue" : "Entregue a " + c.receiverName().strip();
                    shipment.markDelivered(actor, receiver, at);
                }
                trip.markStop(stop.id(), StopStatus.CONCLUIDA);
            }
            case OCORRENCIA -> {
                if (c.note() == null || c.note().isBlank()) {
                    return result(c, "INVALIDA", "Informe o motivo da ocorrência", stop, shipment, trip);
                }
                if (stop.status() != StopStatus.PENDENTE) {
                    return conflict(c, "A parada já foi registrada como " + stop.status(), stop, shipment, trip);
                }
                if (stop.type() == StopType.ENTREGA) {
                    if (shipment.getStatus() != ShipmentStatus.EM_ROTA) {
                        return conflict(c, statusConflict(shipment), stop, shipment, trip);
                    }
                    shipment.registerOccurrence(actor, c.note().strip(), at);
                }
                // Coleta que não deu: a carga continua "criada" e pode entrar numa nova coleta.
                trip.markStop(stop.id(), StopStatus.FALHOU);
            }
        }
        shipmentRepository.save(shipment);
        tripRepository.save(trip);
        TripStop updated = trip.findStop(stop.id()).orElseThrow();
        return result(c, "APLICADA", "Registrado", updated, shipment, trip);
    }

    /** Inicia a viagem e põe em rota as entregas que não esperam coleta nesta mesma viagem. */
    private void startTrip(Trip trip, String actor, Instant at) {
        trip.start();
        for (UUID shipmentId : trip.deliveryShipmentIds()) {
            if (trip.hasPickup(shipmentId)) {
                continue;
            }
            shipmentRepository.findById(shipmentId)
                    .filter(s -> EnumSet.of(ShipmentStatus.CRIADA, ShipmentStatus.COLETADA, ShipmentStatus.OCORRENCIA)
                            .contains(s.getStatus()))
                    .ifPresent(s -> {
                        s.startRoute(actor, at);
                        shipmentRepository.save(s);
                    });
        }
        tripRepository.save(trip);
    }

    private static String statusConflict(Shipment shipment) {
        return "A entrega " + shipment.getTrackingCode().value() + " está como " + shipment.getStatus()
                + " no sistema. Fale com o operador.";
    }

    private static Instant effectiveTime(Instant occurredAt, Instant now) {
        if (occurredAt == null || occurredAt.isAfter(now.plus(MAX_CLOCK_SKEW))) {
            return now;
        }
        return occurredAt;
    }

    private static DriverActionResult conflict(DriverActionCommand c, String message, TripStop stop, Shipment shipment, Trip trip) {
        return result(c, "CONFLITO", message, stop, shipment, trip);
    }

    private static DriverActionResult result(DriverActionCommand c, String outcome, String message, TripStop stop,
                                             Shipment shipment, Trip trip) {
        return new DriverActionResult(c.actionId(), outcome, message,
                stop == null ? c.stopId() : stop.id(),
                stop == null ? null : stop.status().name(),
                shipment == null ? null : shipment.getStatus().name(),
                trip.getStatus().name(),
                false);
    }
}
