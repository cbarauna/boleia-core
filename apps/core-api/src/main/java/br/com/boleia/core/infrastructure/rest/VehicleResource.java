package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.vehicle.VehicleService;
import br.com.boleia.core.domain.user.Role;
import br.com.boleia.core.domain.vehicle.Vehicle;
import br.com.boleia.core.domain.vehicle.VehicleType;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.UUID;

@Tag(name = "Veículos", description = "Frota")
@Path("/v1/vehicles")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({Role.DONO_NAME, Role.OPERADOR_NAME})
public class VehicleResource {

    @Inject
    VehicleService vehicleService;

    @POST
    public Response create(@Valid @NotNull VehicleRequest r) {
        Vehicle created = vehicleService.create(r.plate(), r.type());
        return Response.status(Response.Status.CREATED).entity(VehicleResponse.from(created)).build();
    }

    @PUT
    @Path("/{id}")
    public VehicleResponse update(@PathParam("id") UUID id, @Valid @NotNull VehicleRequest r) {
        return VehicleResponse.from(vehicleService.update(id, r.plate(), r.type()));
    }

    @GET
    @Path("/{id}")
    public Response findById(@PathParam("id") UUID id) {
        return vehicleService.findById(id)
                .map(v -> Response.ok(VehicleResponse.from(v)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    @GET
    public List<VehicleResponse> list(
            @QueryParam("page") @DefaultValue("0") @Min(0) int page,
            @QueryParam("size") @DefaultValue("50") @Min(1) @Max(100) int size) {
        return vehicleService.list(page, size).stream().map(VehicleResponse::from).toList();
    }

    public record VehicleRequest(@NotBlank @Size(max = 8) String plate, VehicleType type) {
    }

    public record VehicleResponse(UUID id, String plate, String type) {
        static VehicleResponse from(Vehicle v) {
            return new VehicleResponse(v.id(), v.plate(), v.type().name());
        }
    }
}
