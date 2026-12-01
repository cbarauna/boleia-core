package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.driveraccess.DriverAccessLink;
import br.com.boleia.core.domain.driveraccess.DriverAccessLinkRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanacheDriverAccessLinkRepository implements DriverAccessLinkRepository {

    @Inject
    DriverAccessLinkEntityPanacheRepo panacheRepo;

    @Override
    public void save(DriverAccessLink link) {
        DriverAccessLinkEntity e = panacheRepo.findByIdOptional(link.id()).orElseGet(DriverAccessLinkEntity::new);
        e.id = link.id();
        e.companyId = link.companyId().toString();
        e.tripId = link.tripId();
        e.codeHash = link.codeHash();
        e.expiresAt = link.expiresAt();
        e.revokedAt = link.revokedAt();
        e.createdAt = link.createdAt();
        panacheRepo.persist(e);
    }

    @Override
    public Optional<DriverAccessLink> findByCodeHash(String codeHash) {
        return panacheRepo.find("codeHash", codeHash).firstResultOptional().map(this::toDomain);
    }

    @Override
    public Optional<DriverAccessLink> findById(UUID id) {
        return panacheRepo.findByIdOptional(id).map(this::toDomain);
    }

    @Override
    public List<DriverAccessLink> findByTrip(UUID companyId, UUID tripId) {
        return panacheRepo.find("companyId = ?1 and tripId = ?2", companyId.toString(), tripId)
                .list().stream().map(this::toDomain).toList();
    }

    private DriverAccessLink toDomain(DriverAccessLinkEntity e) {
        return new DriverAccessLink(e.id, UUID.fromString(e.companyId), e.tripId, e.codeHash, e.expiresAt,
                e.revokedAt, e.createdAt);
    }
}
