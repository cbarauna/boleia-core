package br.com.boleia.core.application.driver;

import br.com.boleia.core.application.shared.PlanLimitException;
import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.company.Company;
import br.com.boleia.core.domain.company.CompanyRepository;
import br.com.boleia.core.domain.company.PlanLimits;
import br.com.boleia.core.domain.driver.Driver;
import br.com.boleia.core.domain.driver.DriverRepository;
import br.com.boleia.core.domain.driver.DriverType;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class DriverService {

    @Inject
    DriverRepository driverRepository;

    @Inject
    CompanyRepository companyRepository;

    @Inject
    TenantContext tenantContext;

    @Transactional
    public Driver create(String name, String phone, DriverType type) {
        UUID companyId = tenantContext.requireCurrentTenant();
        Driver driver = Driver.create(companyId, name, phone, type);
        // Trava a empresa: duas criações simultâneas não furam o limite do plano.
        Company company = companyRepository.findByIdForUpdate(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Empresa não encontrada"));
        int limit = PlanLimits.maxDrivers(company.plan());
        if (driverRepository.count() >= limit) {
            throw new PlanLimitException("O plano " + company.plan().displayName() + " permite até " + limit + " motoristas");
        }
        driverRepository.save(driver);
        return driver;
    }

    @Transactional
    public Driver update(UUID id, String name, String phone, DriverType type) {
        Driver updated = driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Motorista não encontrado"))
                .update(name, phone, type);
        driverRepository.save(updated);
        return updated;
    }

    @Transactional
    public Optional<Driver> findById(UUID id) {
        return driverRepository.findById(id);
    }

    @Transactional
    public List<Driver> search(String query, int page, int size) {
        return driverRepository.search(query, page, size);
    }
}
