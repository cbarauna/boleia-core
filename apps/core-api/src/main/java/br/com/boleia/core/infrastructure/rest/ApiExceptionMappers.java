package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.application.auth.InvalidPasswordException;
import br.com.boleia.core.application.shared.ConflictException;
import br.com.boleia.core.application.shared.InvalidReferenceException;
import br.com.boleia.core.application.shared.PlanLimitException;
import br.com.boleia.core.application.shared.ResourceNotFoundException;
import br.com.boleia.core.domain.shared.DomainValidationException;
import br.com.boleia.core.domain.shipment.InvalidShipmentTransitionException;
import br.com.boleia.core.domain.trip.TripStateException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.Map;

/** Erros de regra de negócio viram respostas JSON {"error": "..."} com o código HTTP certo. */
public class ApiExceptionMappers {

    @ServerExceptionMapper
    public Response validation(DomainValidationException e) {
        return error(Response.Status.BAD_REQUEST, e.getMessage());
    }

    @ServerExceptionMapper
    public Response invalidPassword(InvalidPasswordException e) {
        return error(Response.Status.BAD_REQUEST, e.getMessage());
    }

    @ServerExceptionMapper
    public Response notFound(ResourceNotFoundException e) {
        return error(Response.Status.NOT_FOUND, e.getMessage());
    }

    @ServerExceptionMapper
    public Response conflict(ConflictException e) {
        return error(Response.Status.CONFLICT, e.getMessage());
    }

    @ServerExceptionMapper
    public Response tripState(TripStateException e) {
        return error(Response.Status.CONFLICT, e.getMessage());
    }

    @ServerExceptionMapper
    public Response shipmentTransition(InvalidShipmentTransitionException e) {
        return error(Response.Status.CONFLICT, e.getMessage());
    }

    @ServerExceptionMapper
    public Response invalidReference(InvalidReferenceException e) {
        return error(422, e.getMessage());
    }

    @ServerExceptionMapper
    public Response planLimit(PlanLimitException e) {
        return error(Response.Status.FORBIDDEN, e.getMessage());
    }

    private static Response error(Response.Status status, String message) {
        return error(status.getStatusCode(), message);
    }

    private static Response error(int status, String message) {
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(Map.of("error", message)).build();
    }
}
