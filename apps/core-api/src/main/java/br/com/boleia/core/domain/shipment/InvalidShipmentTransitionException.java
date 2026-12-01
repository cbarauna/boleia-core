package br.com.boleia.core.domain.shipment;

public class InvalidShipmentTransitionException extends RuntimeException {

    public InvalidShipmentTransitionException(ShipmentStatus from, ShipmentStatus to) {
        super("Transição inválida de " + from + " para " + to);
    }
}
