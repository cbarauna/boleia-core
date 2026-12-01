package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.trip.StopStatus;
import br.com.boleia.core.domain.trip.StopType;
import br.com.boleia.core.domain.trip.Trip;
import br.com.boleia.core.domain.trip.TripRepository;
import br.com.boleia.core.domain.trip.TripStatus;
import br.com.boleia.core.domain.trip.TripStop;
import io.quarkus.panache.common.Page;
import io.quarkus.panache.common.Parameters;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class PanacheTripRepository implements TripRepository {

    @Inject
    TripEntityPanacheRepo tripRepo;

    @Inject
    TripStopEntityPanacheRepo stopRepo;

    @Override
    public void save(Trip trip) {
        TripEntity e = tripRepo.find("id", trip.getId()).firstResultOptional().orElseGet(TripEntity::new);
        e.id = trip.getId();
        e.companyId = trip.getCompanyId().toString();
        e.driverId = trip.getDriverId();
        e.vehicleId = trip.getVehicleId();
        e.plannedDate = trip.getPlannedDate();
        e.status = trip.getStatus().name();

        // Sincroniza as paradas pelo id: atualiza as que continuam, remove as que saíram, cria as novas.
        Map<UUID, TripStopEntity> current = e.stops.stream()
                .collect(Collectors.toMap(s -> s.id, Function.identity()));
        List<TripStopEntity> updated = new ArrayList<>();
        for (TripStop stop : trip.getStops()) {
            TripStopEntity s = current.getOrDefault(stop.id(), new TripStopEntity());
            s.id = stop.id();
            s.companyId = e.companyId;
            s.trip = e;
            s.shipmentId = stop.shipmentId();
            s.type = stop.type().name();
            s.sequence = stop.sequence();
            s.status = stop.status().name();
            updated.add(s);
        }
        e.stops.clear();
        e.stops.addAll(updated);
        tripRepo.persist(e);
    }

    @Override
    public Optional<Trip> findById(UUID id) {
        return tripRepo.find("id", id).firstResultOptional().map(this::toDomain);
    }

    @Override
    public Optional<Trip> findByIdForUpdate(UUID id) {
        // Trava com uma consulta só do id: FOR UPDATE junto com a busca das paradas
        // (join) não é aceito pelo Postgres no lado opcional do join.
        List<UUID> locked = tripRepo.getEntityManager()
                .createQuery("select t.id from TripEntity t where t.id = :id", UUID.class)
                .setParameter("id", id)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        return locked.isEmpty() ? Optional.empty() : findById(id);
    }

    @Override
    public List<Trip> search(LocalDate date, TripStatus status, int page, int size) {
        StringBuilder query = new StringBuilder("1 = 1");
        Parameters params = new Parameters();
        if (date != null) {
            query.append(" and plannedDate = :date");
            params.and("date", date);
        }
        if (status != null) {
            query.append(" and status = :status");
            params.and("status", status.name());
        }
        return tripRepo.find(query.toString(), Sort.descending("plannedDate").and("id", Sort.Direction.Descending), params)
                .page(Page.of(page, size)).list().stream().map(this::toDomain).toList();
    }

    @Override
    public List<UUID> findOpenTripsWithStop(UUID shipmentId, StopType type, UUID exceptTripId) {
        return stopRepo.find("shipmentId = ?1 and type = ?2 and trip.status <> ?3",
                        shipmentId, type.name(), TripStatus.FINALIZADA.name())
                .list().stream()
                .map(s -> s.trip.id)
                .filter(tripId -> !tripId.equals(exceptTripId))
                .distinct()
                .toList();
    }

    private Trip toDomain(TripEntity e) {
        List<TripStop> stops = e.stops.stream()
                .map(s -> new TripStop(s.id, s.shipmentId, StopType.valueOf(s.type), s.sequence, StopStatus.valueOf(s.status)))
                .toList();
        return Trip.reconstitute(e.id, UUID.fromString(e.companyId), e.driverId, e.vehicleId, e.plannedDate,
                TripStatus.valueOf(e.status), stops);
    }
}
