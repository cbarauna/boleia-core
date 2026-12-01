package br.com.boleia.core.domain.company;

/** Limites de cada plano (docs de produto). Aplicados: usuários do escritório e motoristas. */
public final class PlanLimits {

    private PlanLimits() {
    }

    /** Usuários do escritório (dono e operadores). Planos pagos: ilimitado. */
    public static int maxOfficeUsers(Plan plan) {
        return plan == Plan.GRATIS ? 2 : Integer.MAX_VALUE;
    }

    /** Motoristas cadastrados. Os planos pagos limitam veículos (15 e 30), ainda não aplicado. */
    public static int maxDrivers(Plan plan) {
        return plan == Plan.GRATIS ? 5 : Integer.MAX_VALUE;
    }
}
