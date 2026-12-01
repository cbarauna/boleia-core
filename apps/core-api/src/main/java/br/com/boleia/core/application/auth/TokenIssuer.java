package br.com.boleia.core.application.auth;

import br.com.boleia.core.domain.user.User;

import java.time.Instant;
import java.util.UUID;

public interface TokenIssuer {

    IssuedToken issue(User user);

    /** Token curto do motorista, restrito a uma viagem (ADR-006). */
    IssuedToken issueDriver(DriverGrant grant);

    record DriverGrant(UUID companyId, UUID driverId, String driverName, UUID tripId, UUID linkId) {
    }

    record IssuedToken(String token, Instant expiresAt) {
    }
}
