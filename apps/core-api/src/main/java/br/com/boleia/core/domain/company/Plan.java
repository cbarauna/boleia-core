package br.com.boleia.core.domain.company;

/** Planos do produto. Só o limite de usuários do escritório é aplicado por enquanto (PlanLimits). */
public enum Plan {
    GRATIS("Grátis"),
    ESSENCIAL("Essencial"),
    PROFISSIONAL("Profissional");

    private final String displayName;

    Plan(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
