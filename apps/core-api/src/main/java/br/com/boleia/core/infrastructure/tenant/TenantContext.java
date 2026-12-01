package br.com.boleia.core.infrastructure.tenant;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.UUID;

@ApplicationScoped
public class TenantContext {

    private static final String DEFAULT_TENANT = "00000000-0000-0000-0000-000000000000";
    private final ThreadLocal<UUID> currentTenant = new ThreadLocal<>();

    public void setCurrentTenant(UUID companyId) {
        currentTenant.set(companyId);
    }

    public String getCurrentTenantOrDefault() {
        UUID tenant = currentTenant.get();
        return tenant != null ? tenant.toString() : DEFAULT_TENANT;
    }

    public UUID requireCurrentTenant() {
        UUID tenant = currentTenant.get();
        if (tenant == null) {
            throw new IllegalStateException("Tenant (company_id) não definido no contexto atual");
        }
        return tenant;
    }

    public void clear() {
        currentTenant.remove();
    }
}
