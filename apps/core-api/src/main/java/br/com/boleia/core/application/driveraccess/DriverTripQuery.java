package br.com.boleia.core.application.driveraccess;

import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.customer.Customer;
import br.com.boleia.core.domain.customer.CustomerRepository;
import br.com.boleia.core.domain.place.Place;
import br.com.boleia.core.domain.place.PlaceRepository;
import br.com.boleia.core.domain.shipment.Shipment;
import br.com.boleia.core.domain.shipment.ShipmentRepository;
import br.com.boleia.core.domain.trip.StopType;
import br.com.boleia.core.domain.trip.Trip;
import br.com.boleia.core.domain.trip.TripRepository;
import br.com.boleia.core.domain.trip.TripStop;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * O que o motorista vê da viagem dele: as paradas na ordem, com o endereço e o nome de quem
 * entrega ou recebe. Só o necessário para rodar a rota (LGPD): sem documento nem contato do cliente.
 */
@ApplicationScoped
public class DriverTripQuery {

    @Inject
    TripRepository tripRepository;

    @Inject
    ShipmentRepository shipmentRepository;

    @Inject
    CustomerRepository customerRepository;

    @Inject
    PlaceRepository placeRepository;

    @Transactional
    public DriverTripView view(UUID tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Viagem não encontrada"));
        List<StopView> stops = trip.getStops().stream().map(this::toView).toList();
        return new DriverTripView(trip.getId(), trip.getPlannedDate(), trip.getStatus().name(), stops);
    }

    private StopView toView(TripStop stop) {
        Shipment shipment = shipmentRepository.findById(stop.shipmentId()).orElseThrow();
        UUID placeId = stop.type() == StopType.COLETA ? shipment.getOriginPlaceId() : shipment.getDestinationPlaceId();
        Place place = placeRepository.findById(placeId).orElseThrow();
        String customerName = customerRepository.findById(shipment.getCustomerId()).map(Customer::name).orElse(null);
        String address = place.street() + ", " + place.number()
                + (place.complement() == null ? "" : " - " + place.complement())
                + (place.district() == null ? "" : ", " + place.district())
                + ", " + place.city() + "/" + place.state()
                + ", CEP " + place.zipCode().replaceFirst("(\\d{5})(\\d{3})", "$1-$2");
        return new StopView(stop.id(), stop.sequence(), stop.type().name(), stop.status().name(),
                shipment.getTrackingCode().value(), customerName, shipment.getPackages(), address,
                place.latitude(), place.longitude());
    }

    public record DriverTripView(UUID id, LocalDate plannedDate, String status, List<StopView> stops) {
    }

    public record StopView(UUID id, int sequence, String type, String status, String trackingCode,
                           String customerName, int packages, String address, Double latitude, Double longitude) {
    }
}
