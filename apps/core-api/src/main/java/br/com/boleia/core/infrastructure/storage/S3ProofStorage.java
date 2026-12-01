package br.com.boleia.core.infrastructure.storage;

import br.com.boleia.core.application.proof.ProofStorage;
import io.quarkus.runtime.Startup;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Comprovantes num bucket S3 privado: SeaweedFS no ambiente local, Cloudflare R2 ou AWS S3 em
 * produção (ADR-009). Dois endereços: o interno (core-api fala com o bucket) e o público, usado nas
 * URLs assinadas que o celular do motorista e o navegador do escritório acessam.
 */
@Startup
@ApplicationScoped
public class S3ProofStorage implements ProofStorage {

    /** O navegador põe estes sozinho (e não deixa o JavaScript definir): não vão na resposta. */
    private static final Set<String> BROWSER_HEADERS = Set.of("host", "content-length");

    @ConfigProperty(name = "boleia.storage.endpoint")
    URI endpoint;

    @ConfigProperty(name = "boleia.storage.public-endpoint")
    URI publicEndpoint;

    @ConfigProperty(name = "boleia.storage.region")
    String region;

    @ConfigProperty(name = "boleia.storage.bucket")
    String bucket;

    @ConfigProperty(name = "boleia.storage.access-key")
    String accessKey;

    @ConfigProperty(name = "boleia.storage.secret-key")
    String secretKey;

    @ConfigProperty(name = "boleia.storage.path-style", defaultValue = "true")
    boolean pathStyle;

    private S3Client client;
    private S3Presigner presigner;

    @PostConstruct
    void init() {
        var credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
        var s3Config = S3Configuration.builder().pathStyleAccessEnabled(pathStyle).build();
        client = S3Client.builder()
                .endpointOverride(endpoint)
                .region(Region.of(region))
                .credentialsProvider(credentials)
                .serviceConfiguration(s3Config)
                .httpClient(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(3))
                        .socketTimeout(Duration.ofSeconds(10))
                        .build())
                // Checksums só quando a operação exige: S3 compatíveis (R2, SeaweedFS) nem sempre aceitam os novos.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
        presigner = S3Presigner.builder()
                .endpointOverride(publicEndpoint)
                .region(Region.of(region))
                .credentialsProvider(credentials)
                .serviceConfiguration(s3Config)
                .build();
    }

    @PreDestroy
    void close() {
        presigner.close();
        client.close();
    }

    @Override
    public PresignedRequest presignUpload(String key, String contentType, long sizeBytes, Duration ttl) {
        var put = PutObjectRequest.builder().bucket(bucket).key(key)
                .contentType(contentType)
                // Assinado junto: o bucket recusa um arquivo de outro tamanho.
                .contentLength(sizeBytes)
                .build();
        return toPresigned(presigner.presignPutObject(b -> b.signatureDuration(ttl).putObjectRequest(put)));
    }

    @Override
    public PresignedRequest presignDownload(String key, Duration ttl) {
        var get = GetObjectRequest.builder().bucket(bucket).key(key).build();
        return toPresigned(presigner.presignGetObject(b -> b.signatureDuration(ttl).getObjectRequest(get)));
    }

    @Override
    public Optional<StoredObject> head(String key) {
        try {
            var head = client.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
            return Optional.of(new StoredObject(head.contentLength(), head.contentType()));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public void delete(String key) {
        client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    }

    private static ProofStorage.PresignedRequest toPresigned(software.amazon.awssdk.awscore.presigner.PresignedRequest presigned) {
        Map<String, String> headers = new LinkedHashMap<>();
        presigned.signedHeaders().forEach((name, values) -> {
            if (!BROWSER_HEADERS.contains(name.toLowerCase())) {
                headers.put(name, String.join(",", values));
            }
        });
        return new ProofStorage.PresignedRequest(URI.create(presigned.url().toString()),
                presigned.httpRequest().method().name(), headers, presigned.expiration());
    }
}
