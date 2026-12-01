package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.customer.CustomerService;
import br.com.boleia.core.domain.customer.Customer;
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

/** Embarcadores e destinatários. */
@Tag(name = "Clientes", description = "Embarcadores e destinatários")
@Path("/v1/customers")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({Role.DONO_NAME, Role.OPERADOR_NAME})
public class CustomerResource {

    @Inject
    CustomerService customerService;

    @POST
    public Response create(@Valid @NotNull CustomerRequest request) {
        Customer created = customerService.create(request.name(), request.document(), request.email(), request.phone());
        return Response.status(Response.Status.CREATED).entity(CustomerResponse.from(created)).build();
    }

    @PUT
    @Path("/{id}")
    public CustomerResponse update(@PathParam("id") UUID id, @Valid @NotNull CustomerRequest request) {
        return CustomerResponse.from(
                customerService.update(id, request.name(), request.document(), request.email(), request.phone()));
    }

    @GET
    @Path("/{id}")
    public Response findById(@PathParam("id") UUID id) {
        return customerService.findById(id)
                .map(c -> Response.ok(CustomerResponse.from(c)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    /** Lista por nome; q filtra por parte do nome ou pelo documento (com ou sem pontuação). */
    @GET
    public List<CustomerResponse> search(
            @QueryParam("q") @Size(max = 160) String query,
            @QueryParam("page") @DefaultValue("0") @Min(0) int page,
            @QueryParam("size") @DefaultValue("50") @Min(1) @Max(100) int size) {
        return customerService.search(query, page, size).stream().map(CustomerResponse::from).toList();
    }

    public record CustomerRequest(
            @NotBlank @Size(max = 160) String name,
            @Size(max = 20) String document,
            @Size(max = 254) String email,
            @Size(max = 20) String phone
    ) {
    }

    public record CustomerResponse(UUID id, String name, String document, String documentType, String email,
                                   String phone) {

        static CustomerResponse from(Customer c) {
            return new CustomerResponse(c.id(), c.name(),
                    c.document() == null ? null : c.document().formatted(),
                    c.document() == null ? null : c.document().type().name(),
                    c.email(), c.phone());
        }
    }
}
