package br.com.boleia.core.domain.trip;

import br.com.boleia.core.domain.shared.DomainValidationException;
import br.com.boleia.core.domain.shared.Ids;
import br.com.boleia.core.domain.shipment.ShipmentStatus;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Viagem (romaneio): um motorista, um veículo opcional, uma data e a lista ordenada de paradas.
 *
 * <p>Regras:
 * <ul>
 *   <li>motorista, veículo, data e paradas só mudam enquanto a viagem está planejada;</li>
 *   <li>cada entrega aparece no máximo uma vez por tipo; se tiver coleta e entrega na mesma
 *       viagem, a coleta vem antes;</li>
 *   <li>a viagem passa para em andamento quando o motorista inicia a primeira parada;</li>
 *   <li>só é finalizada quando todas as entregas com parada de entrega estão entregues ou com
 *       ocorrência.</li>
 * </ul>
 */
public class Trip {

    private static final Set<ShipmentStatus> FINAL_SHIPMENT_STATUSES =
            EnumSet.of(ShipmentStatus.ENTREGUE, ShipmentStatus.OCORRENCIA);

    private final UUID id;
    private final UUID companyId;
    private UUID driverId;
    private UUID vehicleId;
    private LocalDate plannedDate;
    private TripStatus status;
    private List<TripStop> stops;

    private Trip(UUID id, UUID companyId, UUID driverId, UUID vehicleId, LocalDate plannedDate,
                 TripStatus status, List<TripStop> stops) {
        this.id = Objects.requireNonNull(id);
        this.companyId = Objects.requireNonNull(companyId);
        this.driverId = Objects.requireNonNull(driverId, "Motorista é obrigatório");
        this.vehicleId = vehicleId;
        this.plannedDate = Objects.requireNonNull(plannedDate, "Data planejada é obrigatória");
        this.status = Objects.requireNonNull(status);
        this.stops = List.copyOf(stops);
    }

    public static Trip create(UUID companyId, UUID driverId, UUID vehicleId, LocalDate plannedDate) {
        return new Trip(Ids.newId(), companyId, driverId, vehicleId, plannedDate, TripStatus.PLANEJADA, List.of());
    }

    public static Trip reconstitute(UUID id, UUID companyId, UUID driverId, UUID vehicleId, LocalDate plannedDate,
                                    TripStatus status, List<TripStop> stops) {
        return new Trip(id, companyId, driverId, vehicleId, plannedDate, status, stops);
    }

    public void reassign(UUID driverId, UUID vehicleId, LocalDate plannedDate) {
        requirePlanned("alterar motorista, veículo ou data");
        this.driverId = Objects.requireNonNull(driverId, "Motorista é obrigatório");
        this.vehicleId = vehicleId;
        this.plannedDate = Objects.requireNonNull(plannedDate, "Data planejada é obrigatória");
    }

    /** Substitui todas as paradas. A ordem da lista define a sequência (1, 2, 3...). */
    public void replaceStops(List<TripStop.Spec> specs) {
        requirePlanned("alterar as paradas");
        Map<UUID, Integer> pickupPosition = new HashMap<>();
        Set<String> seen = new HashSet<>();
        List<TripStop> newStops = new ArrayList<>();
        for (int i = 0; i < specs.size(); i++) {
            TripStop.Spec spec = specs.get(i);
            if (spec == null || spec.shipmentId() == null || spec.type() == null) {
                throw new DomainValidationException("Parada " + (i + 1) + " precisa de entrega e tipo");
            }
            if (!seen.add(spec.shipmentId() + ":" + spec.type())) {
                throw new DomainValidationException(
                        "A entrega " + spec.shipmentId() + " aparece duas vezes como " + spec.type());
            }
            if (spec.type() == StopType.COLETA) {
                pickupPosition.put(spec.shipmentId(), i);
            }
            newStops.add(new TripStop(Ids.newId(), spec.shipmentId(), spec.type(), i + 1, StopStatus.PENDENTE));
        }
        for (int i = 0; i < specs.size(); i++) {
            TripStop.Spec spec = specs.get(i);
            Integer pickup = pickupPosition.get(spec.shipmentId());
            if (spec.type() == StopType.ENTREGA && pickup != null && pickup > i) {
                throw new DomainValidationException(
                        "A coleta da entrega " + spec.shipmentId() + " precisa vir antes da entrega");
            }
        }
        this.stops = List.copyOf(newStops);
    }

    /** O motorista iniciou a primeira parada. */
    public void start() {
        if (status != TripStatus.PLANEJADA) {
            throw new TripStateException("Só uma viagem planejada pode ser iniciada (atual: " + status + ")");
        }
        if (stops.isEmpty()) {
            throw new TripStateException("A viagem não tem paradas");
        }
        status = TripStatus.EM_ANDAMENTO;
    }

    /**
     * Finaliza a viagem.
     *
     * @param shipmentStatuses status atual de cada entrega da viagem
     */
    public void finish(Map<UUID, ShipmentStatus> shipmentStatuses) {
        if (status != TripStatus.EM_ANDAMENTO) {
            throw new TripStateException("Só uma viagem em andamento pode ser finalizada (atual: " + status + ")");
        }
        List<UUID> pending = deliveryShipmentIds().stream()
                .filter(shipmentId -> !FINAL_SHIPMENT_STATUSES.contains(shipmentStatuses.get(shipmentId)))
                .toList();
        if (!pending.isEmpty()) {
            throw new TripStateException("Ainda há entregas sem baixa nesta viagem: " + pending);
        }
        status = TripStatus.FINALIZADA;
    }

    public Optional<TripStop> findStop(UUID stopId) {
        return stops.stream().filter(s -> s.id().equals(stopId)).findFirst();
    }

    /** Registra o resultado de uma parada pendente (concluída ou com falha). Só com a viagem em andamento. */
    public void markStop(UUID stopId, StopStatus result) {
        if (status != TripStatus.EM_ANDAMENTO) {
            throw new TripStateException("A viagem não está em andamento (atual: " + status + ")");
        }
        if (result == StopStatus.PENDENTE) {
            throw new IllegalArgumentException("Resultado da parada não pode ser PENDENTE");
        }
        TripStop stop = findStop(stopId).orElseThrow(() -> new DomainValidationException("Parada não pertence a esta viagem"));
        if (stop.status() != StopStatus.PENDENTE) {
            throw new TripStateException("A parada já foi registrada como " + stop.status());
        }
        List<TripStop> updated = new ArrayList<>(stops);
        updated.set(updated.indexOf(stop), new TripStop(stop.id(), stop.shipmentId(), stop.type(), stop.sequence(), result));
        this.stops = List.copyOf(updated);
    }

    /** A entrega tem parada de coleta nesta viagem. */
    public boolean hasPickup(UUID shipmentId) {
        return stops.stream().anyMatch(s -> s.shipmentId().equals(shipmentId) && s.type() == StopType.COLETA);
    }

    /** A entrega tem parada de entrega nesta viagem. */
    public boolean hasDelivery(UUID shipmentId) {
        return stops.stream().anyMatch(s -> s.shipmentId().equals(shipmentId) && s.type() == StopType.ENTREGA);
    }

    /** Entregas com parada de entrega nesta viagem, na ordem da rota. */
    public Set<UUID> deliveryShipmentIds() {
        Set<UUID> ids = new LinkedHashSet<>();
        stops.stream().filter(s -> s.type() == StopType.ENTREGA).forEach(s -> ids.add(s.shipmentId()));
        return ids;
    }

    /** Todas as entregas desta viagem (coleta ou entrega), sem repetição. */
    public Set<UUID> shipmentIds() {
        Set<UUID> ids = new LinkedHashSet<>();
        stops.forEach(s -> ids.add(s.shipmentId()));
        return ids;
    }

    public boolean isOpen() {
        return status != TripStatus.FINALIZADA;
    }

    private void requirePlanned(String action) {
        if (status != TripStatus.PLANEJADA) {
            throw new TripStateException("Não é possível " + action + " de uma viagem " + status);
        }
    }

    public UUID getId() { return id; }

    public UUID getCompanyId() { return companyId; }

    public UUID getDriverId() { return driverId; }

    public UUID getVehicleId() { return vehicleId; }

    public LocalDate getPlannedDate() { return plannedDate; }

    public TripStatus getStatus() { return status; }

    public List<TripStop> getStops() { return Collections.unmodifiableList(stops); }
}
