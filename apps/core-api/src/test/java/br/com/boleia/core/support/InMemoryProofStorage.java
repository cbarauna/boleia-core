package br.com.boleia.core.support;

import br.com.boleia.core.application.proof.ProofStorage;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Bucket em memória no lugar do S3 nos testes. O teste "envia" com {@link #put}. */
@Mock
@ApplicationScoped
public class InMemoryProofStorage implements ProofStorage {

    public static final String BASE = "http://s3.teste/boleia-proofs/";

    private final Map<String, StoredObject> objects = new ConcurrentHashMap<>();

    @Override
    public PresignedRequest presignUpload(String key, String contentType, long sizeBytes, Duration ttl) {
        return new PresignedRequest(URI.create(BASE + key + "?X-Amz-Signature=teste"), "PUT",
                Map.of("Content-Type", contentType), Instant.now().plus(ttl));
    }

    @Override
    public PresignedRequest presignDownload(String key, Duration ttl) {
        return new PresignedRequest(URI.create(BASE + key + "?X-Amz-Signature=teste"), "GET", Map.of(),
                Instant.now().plus(ttl));
    }

    @Override
    public Optional<StoredObject> head(String key) {
        return Optional.ofNullable(objects.get(key));
    }

    @Override
    public void delete(String key) {
        objects.remove(key);
    }

    /** Simula o PUT do aparelho na URL assinada. */
    public void put(String uploadUrl, long sizeBytes, String contentType) {
        objects.put(keyOf(uploadUrl), new StoredObject(sizeBytes, contentType));
    }

    public boolean exists(String url) {
        return objects.containsKey(keyOf(url));
    }

    public static String keyOf(String url) {
        String path = url.substring(BASE.length());
        int q = path.indexOf('?');
        return q < 0 ? path : path.substring(0, q);
    }
}
