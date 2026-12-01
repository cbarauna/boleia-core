package br.com.boleia.core.infrastructure.tenant;

import br.com.boleia.core.infrastructure.security.JwtTokenIssuer;
import jakarta.inject.Inject;
import jakarta.json.JsonString;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.ext.Provider;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.UUID;

/**
 * Define a empresa (tenant) da requisição a partir do claim company_id do JWT.
 *
 * <p>A empresa vem só do token assinado, nunca de cabeçalho ou parâmetro que o cliente controle.
 * Sem token válido, as rotas protegidas já respondem 401 antes de chegar aqui com efeito.
 */
@Provider
public class TenantHttpFilter implements ContainerRequestFilter, ContainerResponseFilter {

    @Inject
    TenantContext tenantContext;

    @Inject
    JsonWebToken jwt;

    @Override
    public void filter(ContainerRequestContext requestContext) {
        Object claim = jwt.getClaim(JwtTokenIssuer.COMPANY_CLAIM);
        if (claim == null) {
            return;
        }
        String companyId = claim instanceof JsonString json ? json.getString() : claim.toString();
        tenantContext.setCurrentTenant(UUID.fromString(companyId));
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) {
        tenantContext.clear();
    }
}
