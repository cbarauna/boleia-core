package br.com.boleia.core.infrastructure.tenant;

import io.quarkus.hibernate.orm.PersistenceUnitExtension;
import io.quarkus.hibernate.orm.runtime.tenant.TenantResolver;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
@PersistenceUnitExtension
public class CompanyTenantResolver implements TenantResolver {

    @Inject
    TenantContext tenantContext;

    @Override
    public String getDefaultTenantId() {
        return "00000000-0000-0000-0000-000000000000";
    }

    @Override
    public String resolveTenantId() {
        return tenantContext.getCurrentTenantOrDefault();
    }
}
