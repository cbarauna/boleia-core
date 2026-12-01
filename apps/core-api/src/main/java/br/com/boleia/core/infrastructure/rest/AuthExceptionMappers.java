package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.application.auth.EmailAlreadyRegisteredException;
import br.com.boleia.core.application.auth.InvalidPasswordException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.Map;

public class AuthExceptionMappers {

    @ServerExceptionMapper
    public Response emailAlreadyRegistered(EmailAlreadyRegisteredException e) {
        return error(Response.Status.CONFLICT, e.getMessage());
    }

    @ServerExceptionMapper
    public Response invalidPassword(InvalidPasswordException e) {
        return error(Response.Status.BAD_REQUEST, e.getMessage());
    }

    private static Response error(Response.Status status, String message) {
        return Response.status(status).type(MediaType.APPLICATION_JSON).entity(Map.of("error", message)).build();
    }
}
