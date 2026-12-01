package br.com.boleia.core.application.driveraccess;

import br.com.boleia.core.application.auth.TokenIssuer;
import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.driver.Driver;
import br.com.boleia.core.domain.driver.DriverRepository;
import br.com.boleia.core.domain.driveraccess.DriverAccessLink;
import br.com.boleia.core.domain.driveraccess.DriverAccessLinkRepository;
import br.com.boleia.core.domain.trip.Trip;
import br.com.boleia.core.domain.trip.TripRepository;
import br.com.boleia.core.domain.trip.TripStateException;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

/** Link do motorista e token curto (ADR-006). */
@ApplicationScoped
public class DriverAccessService {

    @Inject
    DriverAccessLinkRepository linkRepository;

    @Inject
    TripRepository tripRepository;

    @Inject
    DriverRepository driverRepository;

    @Inject
    TokenIssuer tokenIssuer;

    @Inject
    TenantContext tenantContext;

    /** Fuso da operação: define o "fim do dia seguinte" da validade do link. */
    @ConfigProperty(name = "boleia.timezone", defaultValue = "America/Sao_Paulo")
    ZoneId zone;

    /** Endereço da PWA do motorista; o código vai no fragmento (#), que o navegador não envia a servidores. */
    @ConfigProperty(name = "boleia.driver-app.url", defaultValue = "http://localhost:5173/motorista/")
    String driverAppUrl;

    /** Gera um link novo para a viagem. O código só aparece nesta resposta. */
    @Transactional
    public IssuedLink issueLink(UUID tripId) {
        Trip trip = loadOpenTrip(tripId);
        DriverAccessLink.Issued issued = DriverAccessLink.issue(trip.getCompanyId(), trip.getId(), Instant.now(), zone);
        linkRepository.save(issued.link());
        return new IssuedLink(driverAppUrl + "#" + issued.code(), issued.link().expiresAt());
    }

    /** Revoga todos os links ativos da viagem. O motorista perde o acesso em até 15 minutos. */
    @Transactional
    public int revokeLinks(UUID tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Viagem não encontrada"));
        Instant now = Instant.now();
        int revoked = 0;
        for (DriverAccessLink link : linkRepository.findByTrip(trip.getCompanyId(), trip.getId())) {
            if (link.revokedAt() == null) {
                linkRepository.save(link.revoke(now));
                revoked++;
            }
        }
        return revoked;
    }

    /**
     * Troca o código do link por um token curto. Vazio se o código não existe, expirou,
     * foi revogado ou a viagem já terminou: o chamador não distingue os casos.
     *
     * <p>Duas transações: o Hibernate fixa a empresa da sessão quando ela abre. A primeira
     * acha o link (tabela sem filtro de empresa); a segunda abre já com a empresa do link.
     */
    public Optional<TokenIssuer.IssuedToken> exchange(String code) {
        Optional<DriverAccessLink> link = QuarkusTransaction.requiringNew()
                .call(() -> linkRepository.findByCodeHash(DriverAccessLink.hash(code)));
        if (link.isEmpty() || !link.get().isActive(Instant.now())) {
            return Optional.empty();
        }
        tenantContext.setCurrentTenant(link.get().companyId());
        return QuarkusTransaction.requiringNew().call(() -> grantFor(link.get()));
    }

    /** Novo token curto enquanto o link continuar ativo (a empresa já vem do token atual). */
    @Transactional
    public Optional<TokenIssuer.IssuedToken> refresh(UUID linkId) {
        return linkRepository.findById(linkId)
                .filter(link -> link.isActive(Instant.now()))
                .flatMap(this::grantFor);
    }

    private Optional<TokenIssuer.IssuedToken> grantFor(DriverAccessLink link) {
        Optional<Trip> trip = tripRepository.findById(link.tripId()).filter(Trip::isOpen);
        if (trip.isEmpty()) {
            return Optional.empty();
        }
        Driver driver = driverRepository.findById(trip.get().getDriverId()).orElseThrow();
        return Optional.of(tokenIssuer.issueDriver(new TokenIssuer.DriverGrant(
                link.companyId(), driver.id(), driver.name(), trip.get().getId(), link.id())));
    }

    private Trip loadOpenTrip(UUID tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Viagem não encontrada"));
        if (!trip.isOpen()) {
            throw new TripStateException("A viagem já foi finalizada");
        }
        return trip;
    }

    public record IssuedLink(String url, Instant expiresAt) {
    }
}
