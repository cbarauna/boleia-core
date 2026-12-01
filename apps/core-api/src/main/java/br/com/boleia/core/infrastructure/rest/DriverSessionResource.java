package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.auth.TokenIssuer;
import br.com.boleia.core.application.driveraccess.DriverAccessService;
import br.com.boleia.core.application.driveraccess.DriverTripQuery;
import br.com.boleia.core.domain.user.Role;
import br.com.boleia.core.infrastructure.security.JwtTokenIssuer;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Rotas da PWA do motorista (ADR-006). */
@Tag(name = "Motorista (PWA)", description = "Rotas usadas pela PWA do motorista, com o token curto")
@Path("/v1/driver")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class DriverSessionResource {

    @Inject
    DriverAccessService driverAccessService;

    @Inject
    DriverTripQuery driverTripQuery;

    @Inject
    JsonWebToken jwt;

    /** Troca o código do link por um token de 15 minutos. */
    @POST
    @Path("/session")
    @PermitAll
    public Response open(@Valid @NotNull SessionRequest request) {
        return toResponse(driverAccessService.exchange(request.code()));
    }

    /** Renova o token enquanto o link continuar ativo; link revogado ou expirado recebe 401. */
    @POST
    @Path("/session/refresh")
    @Consumes(MediaType.WILDCARD)
    @RolesAllowed(Role.MOTORISTA_NAME)
    public Response refresh() {
        return toResponse(driverAccessService.refresh(UUID.fromString(claim(JwtTokenIssuer.LINK_CLAIM))));
    }

    /** A viagem do token, com as paradas na ordem. */
    @GET
    @Path("/trip")
    @RolesAllowed(Role.MOTORISTA_NAME)
    public DriverTripQuery.DriverTripView trip() {
        return driverTripQuery.view(UUID.fromString(claim(JwtTokenIssuer.TRIP_CLAIM)));
    }

    private String claim(String name) {
        Object value = jwt.getClaim(name);
        return value instanceof jakarta.json.JsonString json ? json.getString() : String.valueOf(value);
    }

    private static Response toResponse(Optional<TokenIssuer.IssuedToken> token) {
        return token
                .map(t -> Response.ok(new SessionResponse(t.token(), "Bearer", t.expiresAt()))
                        .header("Cache-Control", "no-store").build())
                .orElseGet(() -> Response.status(Response.Status.UNAUTHORIZED)
                        .entity(Map.of("error", "Link inválido, expirado ou revogado. Fale com o operador."))
                        .build());
    }

    // O código tem 43 caracteres (32 bytes em base64url); o limite evita hash de entradas enormes.
    public record SessionRequest(@NotBlank @Size(max = 100) String code) {
    }

    public record SessionResponse(String accessToken, String tokenType, Instant expiresAt) {
    }
}
