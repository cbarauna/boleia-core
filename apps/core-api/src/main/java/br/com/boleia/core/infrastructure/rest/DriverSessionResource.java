package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.auth.TokenIssuer;
import br.com.boleia.core.application.driveraccess.DriverAccessService;
import br.com.boleia.core.application.driveraccess.DriverTripQuery;
import br.com.boleia.core.application.driveraction.DriverActionCommand;
import br.com.boleia.core.application.driveraction.DriverActionResult;
import br.com.boleia.core.application.driveraction.DriverActionService;
import br.com.boleia.core.application.proof.DeliveryProofService;
import br.com.boleia.core.domain.proof.DeliveryProof;
import br.com.boleia.core.domain.proof.ProofKind;
import br.com.boleia.core.domain.trip.DriverActionType;
import jakarta.validation.constraints.Positive;
import jakarta.ws.rs.PathParam;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.ws.rs.HeaderParam;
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
    DriverActionService driverActionService;

    @Inject
    DeliveryProofService proofService;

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

    /**
     * Registra uma ação do motorista (ADR-007). A Idempotency-Key é um UUID gerado no aparelho:
     * reenviar a mesma ação devolve a mesma resposta. 200 aplicada, 409 conflito com o estado no
     * servidor (fale com o operador), 422 ação inválida. As três ficam guardadas.
     */
    @POST
    @Path("/actions")
    @RolesAllowed(Role.MOTORISTA_NAME)
    public Response action(@HeaderParam("Idempotency-Key") String idempotencyKey, @Valid @NotNull ActionRequest r) {
        UUID actionId;
        try {
            actionId = UUID.fromString(idempotencyKey == null ? "" : idempotencyKey.strip());
        } catch (IllegalArgumentException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", "Cabeçalho Idempotency-Key deve ser um UUID")).build();
        }
        DriverActionResult result = driverActionService.handle(new DriverActionCommand(
                actionId,
                UUID.fromString(claim(JwtTokenIssuer.TRIP_CLAIM)),
                UUID.fromString(jwt.getSubject()),
                UUID.fromString(claim(JwtTokenIssuer.LINK_CLAIM)),
                r.stopId(), r.type(), r.occurredAt(), r.note(), r.receiverName(),
                r.latitude(), r.longitude(), r.accuracy()));
        return Response.status(result.httpStatus()).entity(result).build();
    }

    /**
     * Pede a URL para enviar um comprovante (foto do canhoto ou assinatura) direto ao bucket (ADR-019).
     * O id é um UUID gerado no aparelho: pedir de novo devolve outra URL para o mesmo comprovante,
     * ou nenhuma se o arquivo já foi confirmado (status ENVIADO). O envio é um PUT na URL, com os
     * cabeçalhos devolvidos; depois, confirme em /proofs/{id}/complete.
     */
    @POST
    @Path("/proofs")
    @RolesAllowed(Role.MOTORISTA_NAME)
    public DeliveryProofService.UploadTicket requestProofUpload(@Valid @NotNull ProofRequest r) {
        return proofService.requestUpload(new DeliveryProofService.UploadRequest(
                r.id(), UUID.fromString(claim(JwtTokenIssuer.TRIP_CLAIM)), r.stopId(),
                UUID.fromString(jwt.getSubject()), r.kind(), r.contentType(), r.sizeBytes(), r.capturedAt()));
    }

    /** Confirma o envio: o core-api confere o arquivo no bucket. 409 se ele não chegou ou não confere. */
    @POST
    @Path("/proofs/{id}/complete")
    @Consumes(MediaType.WILDCARD)
    @RolesAllowed(Role.MOTORISTA_NAME)
    public ProofResponse completeProof(@PathParam("id") UUID id) {
        DeliveryProof proof = proofService.complete(UUID.fromString(claim(JwtTokenIssuer.TRIP_CLAIM)), id);
        return new ProofResponse(proof.id(), proof.status().name(), proof.uploadedAt());
    }

    public record ProofRequest(
            @NotNull UUID id,
            @NotNull UUID stopId,
            @NotNull ProofKind kind,
            @NotBlank @Size(max = 32) String contentType,
            @Positive long sizeBytes,
            Instant capturedAt
    ) {
    }

    public record ProofResponse(UUID id, String status, Instant uploadedAt) {
    }

    public record ActionRequest(
            @NotNull UUID stopId,
            @NotNull DriverActionType type,
            Instant occurredAt,
            @Size(max = 500) String note,
            @Size(max = 120) String receiverName,
            @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @DecimalMin("-180") @DecimalMax("180") Double longitude,
            @DecimalMin("0") Double accuracy
    ) {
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
