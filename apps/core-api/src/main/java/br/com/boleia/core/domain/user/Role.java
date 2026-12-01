package br.com.boleia.core.domain.user;

/** Papéis do escritório. Viram o claim "groups" do JWT, usado no @RolesAllowed. */
public enum Role {
    DONO,
    OPERADOR;

    public static final String DONO_NAME = "DONO";
    public static final String OPERADOR_NAME = "OPERADOR";

    /**
     * Papel do token curto do motorista (ADR-006). Não é um valor do enum de propósito:
     * motorista não é usuário do escritório e não pode ser criado em /v1/users.
     */
    public static final String MOTORISTA_NAME = "MOTORISTA";
}
