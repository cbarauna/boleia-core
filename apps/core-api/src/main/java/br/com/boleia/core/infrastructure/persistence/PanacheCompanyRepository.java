package br.com.boleia.core.infrastructure.persistence;

import br.com.boleia.core.domain.company.Company;
import br.com.boleia.core.domain.company.CompanyRepository;
import br.com.boleia.core.domain.company.Plan;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;

import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class PanacheCompanyRepository implements CompanyRepository {

    @Inject
    CompanyEntityPanacheRepo panacheRepo;

    @Override
    public void save(Company company) {
        CompanyEntity entity = panacheRepo.findByIdOptional(company.id()).orElseGet(CompanyEntity::new);
        entity.id = company.id();
        entity.name = company.name();
        entity.plan = company.plan().name();
        entity.createdAt = company.createdAt();
        panacheRepo.persist(entity);
    }

    @Override
    public Optional<Company> findById(UUID id) {
        return panacheRepo.findByIdOptional(id)
                .map(e -> new Company(e.id, e.name, Plan.valueOf(e.plan), e.createdAt));
    }

    @Override
    public Optional<Company> findByIdForUpdate(UUID id) {
        return panacheRepo.findByIdOptional(id, LockModeType.PESSIMISTIC_WRITE)
                .map(e -> new Company(e.id, e.name, Plan.valueOf(e.plan), e.createdAt));
    }
}
