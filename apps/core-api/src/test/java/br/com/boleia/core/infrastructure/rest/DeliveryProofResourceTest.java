package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.infrastructure.jobs.PendingProofCleanupJob;
import br.com.boleia.core.support.InMemoryProofStorage;
import br.com.boleia.core.support.TestAuth;
import br.com.boleia.core.support.TestData;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class DeliveryProofResourceTest {

    @Inject
    InMemoryProofStorage storage;

    @Inject
    PendingProofCleanupJob cleanupJob;

    @Inject
    EntityManager entityManager;

    /** Viagem com uma entrega e o motorista com o token do link. */
    private static final class Cenario {
        final String operador = TestAuth.newCompanyToken();
        final String carga = TestData.createShipment(operador);
        final String trip = TestData.createTrip(operador, TestData.createDriver(operador, "Ana"));
        final String motorista;
        final String parada;

        Cenario() {
            TestData.setStops(operador, trip, List.of(Map.of("shipmentId", carga, "type", "ENTREGA")), 200);
            String url = given().auth().oauth2(operador).when().post("/v1/trips/" + trip + "/driver-link")
                    .then().statusCode(201).extract().path("url");
            motorista = given().contentType(ContentType.JSON).body(Map.of("code", url.substring(url.indexOf('#') + 1)))
                    .when().post("/v1/driver/session").then().statusCode(200).extract().path("accessToken");
            parada = given().auth().oauth2(motorista).when().get("/v1/driver/trip")
                    .then().statusCode(200).extract().path("stops[0].id");
        }

        ValidatableResponse pedir(String id, String stopId, String kind, String contentType, long size) {
            Map<String, Object> body = new HashMap<>();
            body.put("id", id);
            body.put("stopId", stopId);
            body.put("kind", kind);
            body.put("contentType", contentType);
            body.put("sizeBytes", size);
            body.put("capturedAt", Instant.now().minusSeconds(60).toString());
            return given().auth().oauth2(motorista).contentType(ContentType.JSON).body(body)
                    .when().post("/v1/driver/proofs").then();
        }

        ValidatableResponse foto(String id, long size) {
            return pedir(id, parada, "FOTO", "image/jpeg", size);
        }

        ValidatableResponse confirmar(String id) {
            return given().auth().oauth2(motorista).when().post("/v1/driver/proofs/" + id + "/complete").then();
        }
    }

    @Test
    void fotoEnviadaDiretoAoBucketEConfirmadaApareceParaOEscritorio() {
        Cenario c = new Cenario();
        String id = UUID.randomUUID().toString();

        String url = c.foto(id, 300_000).statusCode(200)
                .body("status", equalTo("PENDENTE"))
                .body("upload.method", equalTo("PUT"))
                .body("upload.headers.Content-Type", equalTo("image/jpeg"))
                .body("upload.expiresAt", notNullValue())
                .extract().path("upload.url");
        // Sem dado pessoal na chave: empresa, viagem e o id do comprovante.
        String key = InMemoryProofStorage.keyOf(url);
        assertTrue(key.startsWith("comprovantes/") && key.contains(c.trip) && key.endsWith(id + ".jpg"), key);

        storage.put(url, 300_000, "image/jpeg");
        c.confirmar(id).statusCode(200).body("status", equalTo("ENVIADO")).body("uploadedAt", notNullValue());
        c.confirmar(id).statusCode(200).body("status", equalTo("ENVIADO"));

        // Reenvio do aparelho depois de confirmado: nada a enviar.
        c.foto(id, 300_000).statusCode(200).body("status", equalTo("ENVIADO")).body("upload", nullValue());

        given().auth().oauth2(c.operador).when().get("/v1/shipments/" + c.carga + "/proofs")
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].kind", equalTo("FOTO"))
                .body("[0].stopId", equalTo(c.parada))
                .body("[0].download.method", equalTo("GET"))
                .body("[0].download.url", containsString(id + ".jpg"));
    }

    @Test
    void pendenteRecebeNovaUrlEOEscritorioSoVeConfirmados() {
        Cenario c = new Cenario();
        String id = UUID.randomUUID().toString();
        c.foto(id, 1000).statusCode(200);
        c.foto(id, 1000).statusCode(200).body("status", equalTo("PENDENTE")).body("upload.url", notNullValue());

        given().auth().oauth2(c.operador).when().get("/v1/shipments/" + c.carga + "/proofs")
                .then().statusCode(200).body("$", hasSize(0));
    }

    @Test
    void confirmarSemArquivoOuComArquivoDiferenteDa409() {
        Cenario c = new Cenario();
        String id = UUID.randomUUID().toString();
        String url = c.foto(id, 5000).statusCode(200).extract().path("upload.url");

        c.confirmar(id).statusCode(409).body("error", containsString("ainda não chegou"));

        storage.put(url, 4000, "image/jpeg");
        c.confirmar(id).statusCode(409).body("error", containsString("não confere"));
        assertFalse(storage.exists(url), "o arquivo errado sai do bucket");

        storage.put(url, 5000, "image/jpeg");
        c.confirmar(id).statusCode(200).body("status", equalTo("ENVIADO"));
    }

    @Test
    void assinaturaSoEmPngEComTamanhoLimitado() {
        Cenario c = new Cenario();
        c.pedir(UUID.randomUUID().toString(), c.parada, "ASSINATURA", "image/jpeg", 1000)
                .statusCode(400).body("error", containsString("não aceito"));
        c.pedir(UUID.randomUUID().toString(), c.parada, "ASSINATURA", "image/png", 600 * 1024)
                .statusCode(400).body("error", containsString("até 512 KB"));
        c.pedir(UUID.randomUUID().toString(), c.parada, "FOTO", "application/pdf", 1000).statusCode(400);
        c.pedir(UUID.randomUUID().toString(), c.parada, "ASSINATURA", "image/png", 8000)
                .statusCode(200).body("upload.url", containsString(".png"));
    }

    @Test
    void paradaDeOutraViagemEIdReaproveitadoSaoRecusados() {
        Cenario c = new Cenario();
        Cenario outra = new Cenario();
        c.pedir(UUID.randomUUID().toString(), outra.parada, "FOTO", "image/jpeg", 1000).statusCode(422);

        String id = UUID.randomUUID().toString();
        c.foto(id, 1000).statusCode(200);
        c.foto(id, 2000).statusCode(409).body("error", containsString("outro comprovante"));
    }

    @Test
    void limiteDeComprovantesPorParada() {
        Cenario c = new Cenario();
        for (int i = 0; i < 6; i++) {
            c.foto(UUID.randomUUID().toString(), 1000).statusCode(200);
        }
        c.foto(UUID.randomUUID().toString(), 1000).statusCode(409).body("error", containsString("Limite"));
    }

    @Test
    void outraEmpresaNaoVeOsComprovantesNemConfirmaComOutroToken() {
        Cenario c = new Cenario();
        Cenario outra = new Cenario();
        String id = UUID.randomUUID().toString();
        String url = c.foto(id, 1000).statusCode(200).extract().path("upload.url");
        storage.put(url, 1000, "image/jpeg");

        // Motorista de outra empresa não acha o comprovante (filtro de empresa e da viagem).
        outra.confirmar(id).statusCode(404);
        given().auth().oauth2(outra.operador).when().get("/v1/shipments/" + c.carga + "/proofs").then().statusCode(404);
        // O escritório não usa rotas do motorista, nem o motorista as do escritório.
        given().auth().oauth2(c.operador).contentType(ContentType.JSON).body(Map.of())
                .when().post("/v1/driver/proofs").then().statusCode(403);
        given().auth().oauth2(c.motorista).when().get("/v1/shipments/" + c.carga + "/proofs").then().statusCode(403);
    }

    @Test
    void limpezaApagaPendentesAbandonadosEMantemOsConfirmados() {
        Cenario c = new Cenario();
        String abandonado = UUID.randomUUID().toString();
        String abandonadoUrl = c.foto(abandonado, 1000).statusCode(200).extract().path("upload.url");
        storage.put(abandonadoUrl, 1000, "image/jpeg"); // chegou ao bucket, mas nunca confirmado
        String confirmado = UUID.randomUUID().toString();
        String confirmadoUrl = c.foto(confirmado, 1000).statusCode(200).extract().path("upload.url");
        storage.put(confirmadoUrl, 1000, "image/jpeg");
        c.confirmar(confirmado).statusCode(200);
        envelhecer(abandonado, Duration.ofHours(49));
        envelhecer(confirmado, Duration.ofHours(49));

        cleanupJob.purge(Instant.now());

        assertEquals(0, contar(abandonado));
        assertFalse(storage.exists(abandonadoUrl));
        assertEquals(1, contar(confirmado));
        assertTrue(storage.exists(confirmadoUrl));
        // O aparelho que ainda tem a foto pode recomeçar com o mesmo id.
        c.foto(abandonado, 1000).statusCode(200).body("status", equalTo("PENDENTE"));
    }

    @Transactional
    void envelhecer(String id, Duration idade) {
        entityManager.createNativeQuery("update delivery_proofs set requested_at = :t where id = cast(:id as uuid)")
                .setParameter("t", Instant.now().minus(idade)).setParameter("id", id).executeUpdate();
    }

    @Transactional
    long contar(String id) {
        return ((Number) entityManager.createNativeQuery("select count(*) from delivery_proofs where id = cast(:id as uuid)")
                .setParameter("id", id).getSingleResult()).longValue();
    }
}
