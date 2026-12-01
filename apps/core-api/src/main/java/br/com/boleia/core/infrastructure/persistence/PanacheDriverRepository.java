package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.driver.Driver;
import br.com.boleia.core.domain.driver.DriverRepository;
import br.com.boleia.core.domain.driver.DriverType;
import io.quarkus.panache.common.Page;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanacheDriverRepository implements DriverRepository {

    @Inject
    DriverEntityPanacheRepo panacheRepo;

    @Override
    public void save(Driver driver) {
        DriverEntity e = panacheRepo.find("id", driver.id()).firstResultOptional().orElseGet(DriverEntity::new);
        e.id = driver.id();
        e.companyId = driver.companyId().toString();
        e.name = driver.name();
        e.phone = driver.phone();
        e.type = driver.type().name();
        panacheRepo.persist(e);
    }

    @Override
    public Optional<Driver> findById(UUID id) {
        return panacheRepo.find("id", id).firstResultOptional().map(this::toDomain);
    }

    @Override
    public boolean existsById(UUID id) {
        return panacheRepo.count("id", id) > 0;
    }

    @Override
    public long count() {
        return panacheRepo.count();
    }

    @Override
    public List<Driver> search(String query, int page, int size) {
        if (query == null || query.isBlank()) {
            return panacheRepo.findAll(Sort.by("name")).page(Page.of(page, size)).list()
                    .stream().map(this::toDomain).toList();
        }
        return panacheRepo.find("lower(name) like ?1", Sort.by("name"), "%" + query.strip().toLowerCase(Locale.ROOT) + "%")
                .page(Page.of(page, size)).list().stream().map(this::toDomain).toList();
    }

    private Driver toDomain(DriverEntity e) {
        return new Driver(e.id, UUID.fromString(e.companyId), e.name, e.phone, DriverType.valueOf(e.type));
    }
}
