package br.com.boleia.core.domain.trip;

/** Operação não permitida no estado atual da viagem. A API responde 409. */
public class TripStateException extends RuntimeException {

    public TripStateException(String message) {
        super(message);
    }
}
