package br.com.boleia.core.domain.proof;

import java.util.Set;

/** Tipo de comprovante, com os formatos e o tamanho aceitos para cada um. */
public enum ProofKind {
    /** Foto do canhoto da nota assinado. A PWA reduz para 1600 px em JPEG (~300 KB). */
    FOTO(Set.of("image/jpeg", "image/webp"), 3 * 1024 * 1024),
    /** Assinatura desenhada na tela, em PNG (poucos KB). */
    ASSINATURA(Set.of("image/png"), 512 * 1024);

    private final Set<String> contentTypes;
    private final long maxBytes;

    ProofKind(Set<String> contentTypes, long maxBytes) {
        this.contentTypes = contentTypes;
        this.maxBytes = maxBytes;
    }

    public boolean accepts(String contentType) {
        return contentTypes.contains(contentType);
    }

    public long maxBytes() {
        return maxBytes;
    }

    public Set<String> contentTypes() {
        return contentTypes;
    }
}
