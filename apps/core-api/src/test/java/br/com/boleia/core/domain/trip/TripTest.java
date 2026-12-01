package br.com.boleia.core.domain.trip;

import br.com.boleia.core.domain.shared.DomainValidationException;
import br.com.boleia.core.domain.shipment.ShipmentStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TripTest {

    private final UUID entregaA = UUID.randomUUID();
    private final UUID entregaB = UUID.randomUUID();

    private Trip novaViagem() {
        return Trip.create(UUID.randomUUID(), UUID.randomUUID(), null, LocalDate.of(2026, 12, 2));
    }

    @Test
    void ordemDaListaViraASequenciaDasParadas() {
        Trip trip = novaViagem();
        trip.replaceStops(List.of(
                new TripStop.Spec(entregaA, StopType.COLETA),
                new TripStop.Spec(entregaB, StopType.ENTREGA),
                new TripStop.Spec(entregaA, StopType.ENTREGA)));
        assertEquals(List.of(1, 2, 3), trip.getStops().stream().map(TripStop::sequence).toList());
        assertEquals(List.of(entregaB, entregaA), List.copyOf(trip.deliveryShipmentIds()));
        assertEquals(TripStatus.PLANEJADA, trip.getStatus());
    }

    @Test
    void coletaPrecisaVirAntesDaEntregaDaMesmaCarga() {
        Trip trip = novaViagem();
        assertThrows(DomainValidationException.class, () -> trip.replaceStops(List.of(
                new TripStop.Spec(entregaA, StopType.ENTREGA),
                new TripStop.Spec(entregaA, StopType.COLETA))));
    }

    @Test
    void mesmaEntregaNaoRepeteOMesmoTipo() {
        Trip trip = novaViagem();
        assertThrows(DomainValidationException.class, () -> trip.replaceStops(List.of(
                new TripStop.Spec(entregaA, StopType.ENTREGA),
                new TripStop.Spec(entregaA, StopType.ENTREGA))));
    }

    @Test
    void viagemSemParadasNaoInicia() {
        assertThrows(TripStateException.class, () -> novaViagem().start());
    }

    @Test
    void depoisDeIniciadaNaoMudaParadasNemMotorista() {
        Trip trip = novaViagem();
        trip.replaceStops(List.of(new TripStop.Spec(entregaA, StopType.ENTREGA)));
        trip.start();
        assertEquals(TripStatus.EM_ANDAMENTO, trip.getStatus());
        assertThrows(TripStateException.class, () -> trip.replaceStops(List.of()));
        assertThrows(TripStateException.class, () -> trip.reassign(UUID.randomUUID(), null, LocalDate.now()));
        assertThrows(TripStateException.class, trip::start);
    }

    @Test
    void soFinalizaComTodasAsEntregasEntreguesOuComOcorrencia() {
        Trip trip = novaViagem();
        trip.replaceStops(List.of(
                new TripStop.Spec(entregaA, StopType.ENTREGA),
                new TripStop.Spec(entregaB, StopType.ENTREGA)));

        assertThrows(TripStateException.class, () -> trip.finish(Map.of()), "planejada não finaliza");
        trip.start();
        assertThrows(TripStateException.class, () -> trip.finish(Map.of(
                entregaA, ShipmentStatus.ENTREGUE, entregaB, ShipmentStatus.EM_ROTA)));

        trip.finish(Map.of(entregaA, ShipmentStatus.ENTREGUE, entregaB, ShipmentStatus.OCORRENCIA));
        assertEquals(TripStatus.FINALIZADA, trip.getStatus());
    }
}
