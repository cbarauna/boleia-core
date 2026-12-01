package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.user.UserService;
import br.com.boleia.core.domain.user.Role;
import br.com.boleia.core.domain.user.User;
import br.com.boleia.core.infrastructure.tenant.TenantContext;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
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

import java.util.List;
import java.util.UUID;

/** Equipe do escritório. Só o dono cria usuários; todos veem a equipe. */
@Tag(name = "Equipe", description = "Usuários do escritório (dono e operadores)")
@Path("/v1/users")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserResource {

    @Inject
    UserService userService;

    @Inject
    TenantContext tenantContext;

    @POST
    @RolesAllowed(Role.DONO_NAME)
    public Response create(@Valid @NotNull CreateUserRequest request) {
        Role role = request.role() == null ? Role.OPERADOR : request.role();
        User user = userService.create(tenantContext.requireCurrentTenant(), request.name(), request.email(),
                request.initialPassword(), role);
        return Response.status(Response.Status.CREATED).entity(UserResponse.from(user)).build();
    }

    @GET
    @RolesAllowed({Role.DONO_NAME, Role.OPERADOR_NAME})
    public List<UserResponse> list() {
        return userService.listTeam(tenantContext.requireCurrentTenant()).stream().map(UserResponse::from).toList();
    }

    public record CreateUserRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotNull String initialPassword,
            Role role
    ) {
    }

    /** Nunca inclui o hash da senha. */
    public record UserResponse(UUID id, String name, String email, String role) {

        static UserResponse from(User u) {
            return new UserResponse(u.id(), u.name(), u.email(), u.role().name());
        }
    }
}
