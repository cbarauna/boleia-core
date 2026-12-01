package br.com.boleia.core.application.shared;

/** A operação ultrapassa um limite do plano da empresa. A API responde 403. */
public class PlanLimitException extends RuntimeException {

    public PlanLimitException(String message) {
        super(message);
    }
}
