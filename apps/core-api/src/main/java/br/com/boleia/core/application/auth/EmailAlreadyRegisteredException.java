package br.com.boleia.core.application.auth;

import br.com.boleia.core.application.shared.ConflictException;

public class EmailAlreadyRegisteredException extends ConflictException {

    public EmailAlreadyRegisteredException() {
        super("E-mail já cadastrado");
    }
}
