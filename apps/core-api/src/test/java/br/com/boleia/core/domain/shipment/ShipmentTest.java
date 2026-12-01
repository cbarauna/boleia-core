package br.com.boleia.core.domain.shipment;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ShipmentTest {

    private final UUID companyId = UUID.randomUUID();
    private final UUID customerId = UUID.randomUUID();
    private final UUID originId = UUID.randomUUID();
    private final UUID destinationId = UUID.randomUUID();

    @Test
    void novaEntregaIniciaCriadaComCodigoDeRastreioEEventoInicial() {
        Instant expectedAt = Instant.parse("2026-11-30T18:00:00Z");

        Shipment shipment = Shipment.create(
                companyId,
                customerId,
                originId,
                destinationId,
                expectedAt,
                3,
                45.5,
                "NF-1234",
                "operador-1"
        );

        assertNotNull(shipment.getId());
        assertEquals(companyId, shipment.getCompanyId());
        assertEquals(ShipmentStatus.CRIADA, shipment.getStatus());
        assertTrue(shipment.getTrackingCode().value().startsWith("BOL-"));
        assertEquals(1, shipment.getEvents().size());
        assertEquals(ShipmentStatus.CRIADA, shipment.getEvents().getFirst().newStatus());
    }

    @Test
    void fluxoCompletoDeColetaAteEntregaFunciona() {
        Shipment shipment = novaEntrega();

        shipment.markCollected("motorista-1", Instant.now());
        assertEquals(ShipmentStatus.COLETADA, shipment.getStatus());

        shipment.startRoute("motorista-1", Instant.now());
        assertEquals(ShipmentStatus.EM_ROTA, shipment.getStatus());

        shipment.markDelivered("motorista-1", "Recebido por João", Instant.now());
        assertEquals(ShipmentStatus.ENTREGUE, shipment.getStatus());
        assertEquals(4, shipment.getEvents().size());
    }

    @Test
    void lotacaoPermiteIrDeCriadaDiretoParaEmRota() {
        Shipment shipment = novaEntrega();

        shipment.startRoute("motorista-1", Instant.now());

        assertEquals(ShipmentStatus.EM_ROTA, shipment.getStatus());
    }

    @Test
    void ocorrenciaPodeVoltarParaEmRotaEmReentregaEOperadorPodeReabrirEntrega() {
        Shipment shipment = novaEntrega();
        shipment.startRoute("motorista-1", Instant.now());

        shipment.registerOccurrence("motorista-1", "Destinatário ausente", Instant.now());
        assertEquals(ShipmentStatus.OCORRENCIA, shipment.getStatus());

        shipment.startRoute("motorista-2", Instant.now());
        assertEquals(ShipmentStatus.EM_ROTA, shipment.getStatus());

        shipment.markDelivered("motorista-2", "Entregue na segunda tentativa", Instant.now());
        assertEquals(ShipmentStatus.ENTREGUE, shipment.getStatus());

        shipment.reopenByOperator("operador-1", "Foto do canhoto ilegível", Instant.now());
        assertEquals(ShipmentStatus.EM_ROTA, shipment.getStatus());
    }

    @Test
    void recusaTransicoesInvalidas() {
        Shipment shipment = novaEntrega();

        assertThrows(InvalidShipmentTransitionException.class,
                () -> shipment.markDelivered("motorista-1", "Tentou pular rota", Instant.now()));

        shipment.startRoute("motorista-1", Instant.now());
        shipment.markDelivered("motorista-1", "Entregue", Instant.now());

        assertThrows(InvalidShipmentTransitionException.class,
                () -> shipment.markCollected("motorista-1", Instant.now()));

        assertThrows(InvalidShipmentTransitionException.class,
                () -> shipment.registerOccurrence("motorista-1", "Já entregue", Instant.now()));
    }

    private Shipment novaEntrega() {
        return Shipment.create(
                companyId,
                customerId,
                originId,
                destinationId,
                Instant.parse("2026-11-30T18:00:00Z"),
                1,
                10.0,
                "NF-999",
                "operador-1"
        );
    }
}
