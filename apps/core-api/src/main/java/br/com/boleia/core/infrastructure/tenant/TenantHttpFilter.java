package br.com.boleia.core.infrastructure.tenant;

import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;

import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Provider
public class TenantHttpFilter implements ContainerRequestFilter, ContainerResponseFilter {

    public static final String TENANT_HEADER = "X-Company-Id";

    // Só o formato canônico (8-4-4-4-12 hexadecimais). O UUID.fromString aceita
    // formas abreviadas como "1-2-3-4-5", que gerariam tenants diferentes do esperado.
    private static final Pattern CANONICAL_UUID =
            Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    @Inject
    TenantContext tenantContext;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        String header = requestContext.getHeaderString(TENANT_HEADER);
        if (header == null || header.isBlank()) {
            return;
        }
        String value = header.trim();
        if (!CANONICAL_UUID.matcher(value).matches()) {
            // Erro do cliente: responde 400 em vez de deixar a exceção virar 500.
            requestContext.abortWith(Response.status(Response.Status.BAD_REQUEST)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(Map.of("error", TENANT_HEADER + " deve ser um UUID"))
                    .build());
            return;
        }
        tenantContext.setCurrentTenant(UUID.fromString(value));
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) {
        tenantContext.clear();
    }
}
