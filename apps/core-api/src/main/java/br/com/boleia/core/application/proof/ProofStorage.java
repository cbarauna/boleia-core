package br.com.boleia.core.application.proof;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Onde ficam os arquivos dos comprovantes: um bucket S3 privado (ADR-009). O aparelho envia
 * direto ao bucket por URL assinada; o core-api só assina, confere e apaga.
 */
public interface ProofStorage {

    /** URL assinada de PUT, válida por {@code ttl}, para exatamente este tipo e tamanho. */
    PresignedRequest presignUpload(String key, String contentType, long sizeBytes, Duration ttl);

    /** URL assinada de GET, para o escritório ver o comprovante. */
    PresignedRequest presignDownload(String key, Duration ttl);

    /** Tamanho e tipo do objeto no bucket; vazio se não existe. */
    Optional<StoredObject> head(String key);

    /** Apaga o objeto; não falha se ele não existe. */
    void delete(String key);

    record PresignedRequest(URI url, String method, Map<String, String> headers, Instant expiresAt) {
    }

    record StoredObject(long sizeBytes, String contentType) {
    }
}
