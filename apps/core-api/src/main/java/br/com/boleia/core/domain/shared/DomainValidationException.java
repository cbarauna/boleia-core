package br.com.boleia.core.domain.shared;

/** Dado de entrada que viola uma regra do domínio. A API responde 400 com a mensagem. */
public class DomainValidationException extends RuntimeException {

    public DomainValidationException(String message) {
        super(message);
    }
}
