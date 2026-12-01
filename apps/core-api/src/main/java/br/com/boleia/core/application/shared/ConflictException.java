package br.com.boleia.core.application.shared;

/** Conflito com um dado já cadastrado (e-mail, documento). A API responde 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
