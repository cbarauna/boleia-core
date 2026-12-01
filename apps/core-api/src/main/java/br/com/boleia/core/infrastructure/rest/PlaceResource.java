package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.place.PlaceService;
import br.com.boleia.core.domain.place.Place;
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

/** Endereços de coleta e entrega. */
@Tag(name = "Locais", description = "Endereços de coleta e entrega")
@Path("/v1/places")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({Role.DONO_NAME, Role.OPERADOR_NAME})
public class PlaceResource {

    @Inject
    PlaceService placeService;

    @POST
    public Response create(@Valid @NotNull PlaceRequest request) {
        Place created = placeService.create(request.toData());
        return Response.status(Response.Status.CREATED).entity(PlaceResponse.from(created)).build();
    }

    @PUT
    @Path("/{id}")
    public PlaceResponse update(@PathParam("id") UUID id, @Valid @NotNull PlaceRequest request) {
        return PlaceResponse.from(placeService.update(id, request.toData()));
    }

    @GET
    @Path("/{id}")
    public Response findById(@PathParam("id") UUID id) {
        return placeService.findById(id)
                .map(p -> Response.ok(PlaceResponse.from(p)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    /** Lista por cidade; q filtra por parte do rótulo, logradouro ou cidade, ou pelo CEP. */
    @GET
    public List<PlaceResponse> search(
            @QueryParam("q") @Size(max = 160) String query,
            @QueryParam("page") @DefaultValue("0") @Min(0) int page,
            @QueryParam("size") @DefaultValue("50") @Min(1) @Max(100) int size) {
        return placeService.search(query, page, size).stream().map(PlaceResponse::from).toList();
    }

    public record PlaceRequest(
            @Size(max = 120) String label,
            @NotBlank @Size(max = 9) String zipCode,
            @NotBlank @Size(max = 160) String street,
            @Size(max = 20) String number,
            @Size(max = 120) String complement,
            @Size(max = 120) String district,
            @NotBlank @Size(max = 120) String city,
            @NotBlank @Size(max = 2) String state,
            Double latitude,
            Double longitude
    ) {
        PlaceService.PlaceData toData() {
            return new PlaceService.PlaceData(label, zipCode, street, number, complement, district, city, state,
                    latitude, longitude);
        }
    }

    public record PlaceResponse(UUID id, String label, String zipCode, String street, String number,
                                String complement, String district, String city, String state,
                                Double latitude, Double longitude) {

        static PlaceResponse from(Place p) {
            return new PlaceResponse(p.id(), p.label(), p.zipCode().replaceFirst("(\\d{5})(\\d{3})", "$1-$2"),
                    p.street(), p.number(), p.complement(), p.district(), p.city(), p.state().name(),
                    p.latitude(), p.longitude());
        }
    }
}
