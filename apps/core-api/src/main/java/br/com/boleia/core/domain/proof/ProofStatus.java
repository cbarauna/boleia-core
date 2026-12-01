package br.com.boleia.core.domain.proof;

public enum ProofStatus {
    /** URL de envio entregue ao aparelho; o arquivo ainda não foi confirmado no bucket. */
    PENDENTE,
    /** O core-api conferiu o objeto no bucket (existe, com o tamanho e o tipo declarados). */
    ENVIADO
}
