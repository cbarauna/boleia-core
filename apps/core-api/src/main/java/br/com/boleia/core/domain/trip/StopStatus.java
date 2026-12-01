package br.com.boleia.core.domain.trip;

/** Status da parada. Muda com as ações do motorista (passo 4 do roadmap). */
public enum StopStatus {
    PENDENTE,
    CONCLUIDA,
    FALHOU
}
