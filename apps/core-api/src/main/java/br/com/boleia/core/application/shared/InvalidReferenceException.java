package br.com.boleia.core.application.shared;

/** Um id informado não aponta para um cadastro desta empresa. A API responde 422. */
public class InvalidReferenceException extends RuntimeException {

    public InvalidReferenceException(String message) {
        super(message);
    }
}
