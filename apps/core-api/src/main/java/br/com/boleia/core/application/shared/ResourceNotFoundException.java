package br.com.boleia.core.application.shared;

/** Recurso não existe nesta empresa. A API responde 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
