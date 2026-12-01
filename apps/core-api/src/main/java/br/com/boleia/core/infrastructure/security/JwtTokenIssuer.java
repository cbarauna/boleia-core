package br.com.boleia.core.infrastructure.security;

import br.com.boleia.core.application.auth.TokenIssuer;
import br.com.boleia.core.domain.user.Role;
import br.com.boleia.core.domain.user.User;
import io.quarkus.runtime.StartupEvent;
import io.smallrye.jwt.auth.principal.JWTParser;
import io.smallrye.jwt.auth.principal.ParseException;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

/**
 * Emite o JWT do escritório, assinado com RS256. Quem valida só precisa da chave pública
 * (o tracking-service em Go, por exemplo).
 *
 * <p>Claims: sub = id do usuário, upn = e-mail, groups = papel, company_id = empresa (o tenant).
 */
@ApplicationScoped
public class JwtTokenIssuer implements TokenIssuer {

    public static final String COMPANY_CLAIM = "company_id";
    public static final String TRIP_CLAIM = "trip_id";
    public static final String LINK_CLAIM = "link_id";

    @ConfigProperty(name = "mp.jwt.verify.issuer")
    String issuer;

    @ConfigProperty(name = "boleia.jwt.lifespan", defaultValue = "PT8H")
    Duration lifespan;

    @ConfigProperty(name = "boleia.jwt.driver-lifespan", defaultValue = "PT15M")
    Duration driverLifespan;

    @Inject
    JWTParser parser;

    /**
     * Confere as chaves ao subir: assina um token de teste e o valida com a chave pública.
     * Sem isso, uma chave inválida ou um par trocado só apareceria como erro 500 no primeiro login,
     * com a aplicação marcada como saudável.
     */
    void checkKeys(@Observes StartupEvent event) {
        try {
            String probe = Jwt.issuer(issuer).subject("verificacao-de-chaves").expiresIn(60).sign();
            parser.parse(probe);
        } catch (ParseException | RuntimeException e) {
            throw new IllegalStateException(
                    "Chaves do JWT inválidas: confira JWT_PRIVATE_KEY e JWT_PUBLIC_KEY (gere com deploy/gen-jwt-keys.sh)", e);
        }
    }

    @Override
    public IssuedToken issue(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(lifespan);
        String token = Jwt.issuer(issuer)
                .subject(user.id().toString())
                .upn(user.email())
                .groups(Set.of(user.role().name()))
                .claim(COMPANY_CLAIM, user.companyId().toString())
                .claim("name", user.name())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .sign();
        return new IssuedToken(token, expiresAt);
    }

    /**
     * Token do motorista: groups = MOTORISTA, sub = id do motorista, com a empresa, a viagem e o
     * link que o originou. Vale 15 minutos; a renovação confere se o link continua ativo.
     */
    @Override
    public IssuedToken issueDriver(DriverGrant grant) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(driverLifespan);
        String token = Jwt.issuer(issuer)
                .subject(grant.driverId().toString())
                .groups(Set.of(Role.MOTORISTA_NAME))
                .claim(COMPANY_CLAIM, grant.companyId().toString())
                .claim(TRIP_CLAIM, grant.tripId().toString())
                .claim(LINK_CLAIM, grant.linkId().toString())
                .claim("name", grant.driverName())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .sign();
        return new IssuedToken(token, expiresAt);
    }
}
