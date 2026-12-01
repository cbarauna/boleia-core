package br.com.boleia.core.domain.user;

/** Papéis do escritório. Viram o claim "groups" do JWT, usado no @RolesAllowed. */
public enum Role {
    DONO,
    OPERADOR;

    public static final String DONO_NAME = "DONO";
    public static final String OPERADOR_NAME = "OPERADOR";
}
