package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.proof.DeliveryProofService;
import br.com.boleia.core.application.shipment.ShipmentService;
import br.com.boleia.core.domain.shipment.Shipment;
import br.com.boleia.core.domain.user.Role;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Tag(name = "Entregas", description = "Entregas e código de rastreio")
@Path("/v1/shipments")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({Role.DONO_NAME, Role.OPERADOR_NAME})
public class ShipmentResource {

    @Inject
    ShipmentService shipmentService;

    @Inject
    DeliveryProofService proofService;

    @Inject
    JsonWebToken jwt;

    @POST
    public Response create(@Valid CreateShipmentRequest request) {
        Shipment created = shipmentService.create(
                request.customerId(),
                request.originPlaceId(),
                request.destinationPlaceId(),
                request.expectedDeliveryAt(),
                request.packages(),
                request.weightKg(),
                request.invoiceNumber(),
                // Quem criou: o id do usuário logado.
                "usuario:" + jwt.getSubject()
        );
        return Response.status(Response.Status.CREATED).entity(ShipmentResponse.from(created)).build();
    }

    @GET
    public List<ShipmentResponse> list() {
        return shipmentService.list().stream().map(ShipmentResponse::from).toList();
    }

    @GET
    @Path("/{id}")
    public Response findById(@PathParam("id") UUID id) {
        return shipmentService.findById(id)
                .map(s -> Response.ok(ShipmentResponse.from(s)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    /**
     * Comprovantes confirmados da entrega (fotos do canhoto e assinaturas), na ordem em que foram
     * tirados. Cada um traz um link de download válido por 5 minutos: peça a lista de novo para renovar.
     */
    @GET
    @Path("/{id}/proofs")
    public List<DeliveryProofService.ProofView> proofs(@PathParam("id") UUID id) {
        return proofService.listForShipment(id);
    }

    public record CreateShipmentRequest(
            @NotNull UUID customerId,
            @NotNull UUID originPlaceId,
            @NotNull UUID destinationPlaceId,
            Instant expectedDeliveryAt,
            @Min(1) int packages,
            @Min(0) double weightKg,
            String invoiceNumber
    ) {
    }

    public record ShipmentResponse(
            UUID id,
            UUID companyId,
            String trackingCode,
            String status,
            int packages,
            double weightKg,
            String invoiceNumber
    ) {
        static ShipmentResponse from(Shipment shipment) {
            return new ShipmentResponse(
                    shipment.getId(),
                    shipment.getCompanyId(),
                    shipment.getTrackingCode().value(),
                    shipment.getStatus().name(),
                    shipment.getPackages(),
                    shipment.getWeightKg(),
                    shipment.getInvoiceNumber()
            );
        }
    }
}
