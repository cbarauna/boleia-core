package br.com.boleia.core.domain.company;

/** Limites de cada plano (docs de produto). Só o de usuários do escritório é aplicado por enquanto. */
public final class PlanLimits {

    private PlanLimits() {
    }

    /** Usuários do escritório (dono e operadores). Planos pagos: ilimitado. */
    public static int maxOfficeUsers(Plan plan) {
        return plan == Plan.GRATIS ? 2 : Integer.MAX_VALUE;
    }
}
