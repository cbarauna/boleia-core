package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.driver.DriverService;
import br.com.boleia.core.domain.driver.Driver;
import br.com.boleia.core.domain.driver.DriverType;
import br.com.boleia.core.domain.user.Role;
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

@Tag(name = "Motoristas", description = "Motoristas próprios e agregados")
@Path("/v1/drivers")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({Role.DONO_NAME, Role.OPERADOR_NAME})
public class DriverResource {

    @Inject
    DriverService driverService;

    @POST
    public Response create(@Valid @NotNull DriverRequest r) {
        Driver created = driverService.create(r.name(), r.phone(), r.type());
        return Response.status(Response.Status.CREATED).entity(DriverResponse.from(created)).build();
    }

    @PUT
    @Path("/{id}")
    public DriverResponse update(@PathParam("id") UUID id, @Valid @NotNull DriverRequest r) {
        return DriverResponse.from(driverService.update(id, r.name(), r.phone(), r.type()));
    }

    @GET
    @Path("/{id}")
    public Response findById(@PathParam("id") UUID id) {
        return driverService.findById(id)
                .map(d -> Response.ok(DriverResponse.from(d)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    @GET
    public List<DriverResponse> search(
            @QueryParam("q") @Size(max = 120) String query,
            @QueryParam("page") @DefaultValue("0") @Min(0) int page,
            @QueryParam("size") @DefaultValue("50") @Min(1) @Max(100) int size) {
        return driverService.search(query, page, size).stream().map(DriverResponse::from).toList();
    }

    public record DriverRequest(@NotBlank @Size(max = 120) String name, @NotBlank @Size(max = 20) String phone,
                                DriverType type) {
    }

    public record DriverResponse(UUID id, String name, String phone, String type) {
        static DriverResponse from(Driver d) {
            return new DriverResponse(d.id(), d.name(), d.phone(), d.type().name());
        }
    }
}
