package br.com.boleia.core.application.auth;

import br.com.boleia.core.domain.user.User;

import java.time.Instant;

public interface TokenIssuer {

    IssuedToken issue(User user);

    record IssuedToken(String token, Instant expiresAt) {
    }
}
