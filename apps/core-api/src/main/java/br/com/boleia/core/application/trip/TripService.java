package br.com.boleia.core.application.trip;

import br.com.boleia.core.application.shared.ConflictException;
import br.com.boleia.core.application.shared.InvalidReferenceException;
import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.driver.DriverRepository;
import br.com.boleia.core.domain.shipment.Shipment;
import br.com.boleia.core.domain.shipment.ShipmentRepository;
import br.com.boleia.core.domain.shipment.ShipmentStatus;
import br.com.boleia.core.domain.trip.StopType;
import br.com.boleia.core.domain.trip.Trip;
import br.com.boleia.core.domain.trip.TripRepository;
import br.com.boleia.core.domain.trip.TripStatus;
import br.com.boleia.core.domain.trip.TripStop;
import br.com.boleia.core.domain.vehicle.VehicleRepository;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class TripService {

    @Inject
    TripRepository tripRepository;

    @Inject
    DriverRepository driverRepository;

    @Inject
    VehicleRepository vehicleRepository;

    @Inject
    ShipmentRepository shipmentRepository;

    @Inject
    TenantContext tenantContext;

    @Transactional
    public Trip create(UUID driverId, UUID vehicleId, LocalDate plannedDate) {
        checkDriverAndVehicle(driverId, vehicleId);
        Trip trip = Trip.create(tenantContext.requireCurrentTenant(), driverId, vehicleId, plannedDate);
        tripRepository.save(trip);
        return trip;
    }

    @Transactional
    public Trip reassign(UUID tripId, UUID driverId, UUID vehicleId, LocalDate plannedDate) {
        Trip trip = load(tripId);
        checkDriverAndVehicle(driverId, vehicleId);
        trip.reassign(driverId, vehicleId, plannedDate);
        tripRepository.save(trip);
        return trip;
    }

    /** Monta a rota: substitui todas as paradas, na ordem da lista. */
    @Transactional
    public Trip replaceStops(UUID tripId, List<TripStop.Spec> specs) {
        Trip trip = load(tripId);
        for (TripStop.Spec spec : specs) {
            if (spec == null || spec.shipmentId() == null || spec.type() == null) {
                continue; // o domínio recusa com a posição da parada
            }
            Shipment shipment = shipmentRepository.findById(spec.shipmentId())
                    .orElseThrow(() -> new InvalidReferenceException("Entrega não encontrada: " + spec.shipmentId()));
            checkShipmentFitsStop(shipment, spec.type());
            List<UUID> others = tripRepository.findOpenTripsWithStop(shipment.getId(), spec.type(), trip.getId());
            if (!others.isEmpty()) {
                throw new ConflictException("A entrega " + shipment.getTrackingCode().value() + " já tem "
                        + spec.type() + " na viagem " + others.getFirst());
            }
        }
        trip.replaceStops(specs);
        tripRepository.save(trip);
        return trip;
    }

    @Transactional
    public Trip finish(UUID tripId) {
        Trip trip = load(tripId);
        Map<UUID, ShipmentStatus> statuses = new HashMap<>();
        for (UUID shipmentId : trip.deliveryShipmentIds()) {
            shipmentRepository.findById(shipmentId).ifPresent(s -> statuses.put(shipmentId, s.getStatus()));
        }
        trip.finish(statuses);
        tripRepository.save(trip);
        return trip;
    }

    @Transactional
    public Optional<Trip> findById(UUID id) {
        return tripRepository.findById(id);
    }

    @Transactional
    public List<Trip> search(LocalDate date, TripStatus status, int page, int size) {
        return tripRepository.search(date, status, page, size);
    }

    private Trip load(UUID tripId) {
        return tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Viagem não encontrada"));
    }

    private void checkDriverAndVehicle(UUID driverId, UUID vehicleId) {
        if (driverId == null || !driverRepository.existsById(driverId)) {
            throw new InvalidReferenceException("Motorista não encontrado: " + driverId);
        }
        if (vehicleId != null && !vehicleRepository.existsById(vehicleId)) {
            throw new InvalidReferenceException("Veículo não encontrado: " + vehicleId);
        }
    }

    /** Coleta só para entrega ainda não coletada; entrega já concluída não entra em viagem. */
    private static void checkShipmentFitsStop(Shipment shipment, StopType type) {
        String code = shipment.getTrackingCode().value();
        if (shipment.getStatus() == ShipmentStatus.ENTREGUE) {
            throw new ConflictException("A entrega " + code + " já foi entregue");
        }
        if (type == StopType.COLETA && shipment.getStatus() != ShipmentStatus.CRIADA) {
            throw new ConflictException("A entrega " + code + " já foi coletada (status " + shipment.getStatus() + ")");
        }
    }
}
