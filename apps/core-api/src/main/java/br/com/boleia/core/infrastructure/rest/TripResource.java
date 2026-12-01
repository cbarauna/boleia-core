package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.driveraccess.DriverAccessService;
import br.com.boleia.core.application.trip.TripService;
import br.com.boleia.core.domain.trip.StopType;
import br.com.boleia.core.domain.trip.Trip;
import br.com.boleia.core.domain.trip.TripStatus;
import br.com.boleia.core.domain.trip.TripStop;
import br.com.boleia.core.domain.user.Role;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Viagens (romaneios): motorista, veículo, data e a ordem das paradas. */
@Tag(name = "Viagens", description = "Romaneios: motorista, data, paradas e link do motorista")
@Path("/v1/trips")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({Role.DONO_NAME, Role.OPERADOR_NAME})
public class TripResource {

    @Inject
    TripService tripService;

    @Inject
    DriverAccessService driverAccessService;

    @POST
    public Response create(@Valid @NotNull TripRequest r) {
        Trip trip = tripService.create(r.driverId(), r.vehicleId(), r.plannedDate());
        return Response.status(Response.Status.CREATED).entity(TripResponse.from(trip)).build();
    }

    @PUT
    @Path("/{id}")
    public TripResponse reassign(@PathParam("id") UUID id, @Valid @NotNull TripRequest r) {
        return TripResponse.from(tripService.reassign(id, r.driverId(), r.vehicleId(), r.plannedDate()));
    }

    /** Define a rota: a ordem da lista é a ordem das paradas. Só enquanto a viagem está planejada. */
    @PUT
    @Path("/{id}/stops")
    public TripResponse replaceStops(@PathParam("id") UUID id, @NotNull @Size(max = 200) List<@Valid @NotNull StopRequest> stops) {
        List<TripStop.Spec> specs = stops.stream().map(s -> new TripStop.Spec(s.shipmentId(), s.type())).toList();
        return TripResponse.from(tripService.replaceStops(id, specs));
    }

    /** Fecha a viagem; exige todas as entregas com baixa (entregue ou ocorrência). */
    @POST
    @Path("/{id}/finish")
    @Consumes(MediaType.WILDCARD) // ação sem corpo: aceita POST sem Content-Type
    public TripResponse finish(@PathParam("id") UUID id) {
        return TripResponse.from(tripService.finish(id));
    }

    @GET
    @Path("/{id}")
    public Response findById(@PathParam("id") UUID id) {
        return tripService.findById(id)
                .map(t -> Response.ok(TripResponse.from(t)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    @GET
    public List<TripResponse> search(
            @QueryParam("date") LocalDate date,
            @QueryParam("status") TripStatus status,
            @QueryParam("page") @DefaultValue("0") @Min(0) int page,
            @QueryParam("size") @DefaultValue("50") @Min(1) @Max(100) int size) {
        return tripService.search(date, status, page, size).stream().map(TripResponse::from).toList();
    }

    /**
     * Gera o link do motorista. A URL traz o código e só aparece nesta resposta:
     * o operador envia por WhatsApp; o banco guarda só o hash.
     */
    @POST
    @Path("/{id}/driver-link")
    @Consumes(MediaType.WILDCARD)
    public Response issueDriverLink(@PathParam("id") UUID id) {
        DriverAccessService.IssuedLink link = driverAccessService.issueLink(id);
        return Response.status(Response.Status.CREATED)
                .header("Cache-Control", "no-store")
                .entity(new DriverLinkResponse(link.url(), link.expiresAt()))
                .build();
    }

    /** Revoga os links ativos da viagem: o motorista perde o acesso em até 15 minutos. */
    @DELETE
    @Path("/{id}/driver-link")
    public Map<String, Integer> revokeDriverLinks(@PathParam("id") UUID id) {
        return Map.of("revoked", driverAccessService.revokeLinks(id));
    }

    public record TripRequest(@NotNull UUID driverId, UUID vehicleId, @NotNull LocalDate plannedDate) {
    }

    public record StopRequest(@NotNull UUID shipmentId, @NotNull StopType type) {
    }

    public record DriverLinkResponse(String url, Instant expiresAt) {
    }

    public record TripResponse(UUID id, UUID driverId, UUID vehicleId, LocalDate plannedDate, String status,
                               List<StopResponse> stops) {
        static TripResponse from(Trip t) {
            return new TripResponse(t.getId(), t.getDriverId(), t.getVehicleId(), t.getPlannedDate(),
                    t.getStatus().name(), t.getStops().stream().map(StopResponse::from).toList());
        }
    }

    public record StopResponse(UUID id, int sequence, UUID shipmentId, String type, String status) {
        static StopResponse from(TripStop s) {
            return new StopResponse(s.id(), s.sequence(), s.shipmentId(), s.type().name(), s.status().name());
        }
    }
}
