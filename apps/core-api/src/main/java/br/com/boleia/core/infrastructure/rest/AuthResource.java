package br.com.boleia.core.infrastructure.rest;

import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import br.com.boleia.core.application.auth.AuthService;
import br.com.boleia.core.application.user.UserService;
import br.com.boleia.core.infrastructure.security.JwtTokenIssuer;
import br.com.boleia.core.domain.user.Role;
import jakarta.annotation.security.PermitAll;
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
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Tag(name = "Autenticação", description = "Cadastro da empresa, login, usuário logado e troca de senha")
@Path("/v1/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    AuthService authService;

    @Inject
    UserService userService;

    @Inject
    JsonWebToken jwt;

    /** Troca a própria senha, confirmando a atual. */
    @PUT
    @Path("/password")
    @RolesAllowed({Role.DONO_NAME, Role.OPERADOR_NAME})
    public Response changePassword(@Valid @NotNull ChangePasswordRequest request) {
        userService.changePassword(UUID.fromString(jwt.getSubject()), request.currentPassword(), request.newPassword());
        return Response.noContent().build();
    }

    public record ChangePasswordRequest(@NotNull @Size(max = 200) String currentPassword, @NotNull String newPassword) {
    }

    /** Cadastro público: cria a transportadora e o usuário dono. */
    @POST
    @Path("/signup")
    @PermitAll
    public Response signUp(@Valid @NotNull SignUpRequest request) {
        AuthService.Session session = authService.signUp(
                request.companyName(), request.name(), request.email(), request.password());
        return Response.status(Response.Status.CREATED).entity(SessionResponse.from(session)).build();
    }

    @POST
    @Path("/login")
    @PermitAll
    public Response login(@Valid @NotNull LoginRequest request) {
        return authService.login(request.email(), request.password())
                .map(session -> Response.ok(SessionResponse.from(session)).build())
                // Mesma resposta para e-mail inexistente e senha errada.
                .orElseGet(() -> Response.status(Response.Status.UNAUTHORIZED)
                        .entity(Map.of("error", "E-mail ou senha inválidos"))
                        .build());
    }

    /** Quem está logado, a partir do próprio token. */
    @GET
    @Path("/me")
    @RolesAllowed({Role.DONO_NAME, Role.OPERADOR_NAME})
    public MeResponse me() {
        return new MeResponse(
                UUID.fromString(jwt.getSubject()),
                jwt.getClaim("name"),
                jwt.getName(),
                jwt.getGroups().stream().findFirst().orElse(null),
                UUID.fromString(jwt.getClaim(JwtTokenIssuer.COMPANY_CLAIM)));
    }

    public record SignUpRequest(
            @NotBlank @Size(max = 120) String companyName,
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotNull String password
    ) {
    }

    public record LoginRequest(
            @NotBlank @Size(max = 254) String email,
            @NotNull @Size(max = 200) String password
    ) {
    }

    public record SessionResponse(String accessToken, String tokenType, Instant expiresAt, UserView user) {

        static SessionResponse from(AuthService.Session s) {
            return new SessionResponse(s.token(), "Bearer", s.expiresAt(), new UserView(
                    s.user().id(), s.user().name(), s.user().email(), s.user().role().name(),
                    s.company().id(), s.company().name()));
        }
    }

    public record UserView(UUID id, String name, String email, String role, UUID companyId, String companyName) {
    }

    public record MeResponse(UUID id, String name, String email, String role, UUID companyId) {
    }
}
