package br.com.boleia.core.infrastructure.jobs;

import br.com.boleia.core.support.TestAuth;
import br.com.boleia.core.support.TestData;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@QuarkusTest
class LocationRetentionJobTest {

    @Inject
    LocationRetentionJob job;

    @Inject
    EntityManager entityManager;

    @Test
    void apagaSoALocalizacaoDasAcoesComMaisDe90Dias() {
        String antiga = registrarAcaoComGps();
        String recente = registrarAcaoComGps();
        envelhecer(antiga, Duration.ofDays(91));

        job.purge(Instant.now());

        assertNull(coordenada(antiga), "ação de 91 dias perde a localização");
        assertNotNull(coordenada(recente), "ação recente mantém a localização");
        assertEquals("CONCLUIR", tipo(antiga), "a ação em si continua registrada");
    }

    private static String registrarAcaoComGps() {
        String operador = TestAuth.newCompanyToken();
        String trip = TestData.createTrip(operador, TestData.createDriver(operador, "Ana"));
        TestData.setStops(operador, trip, List.of(Map.of("shipmentId", TestData.createShipment(operador), "type", "ENTREGA")), 200);
        String url = given().auth().oauth2(operador).when().post("/v1/trips/" + trip + "/driver-link").then().extract().path("url");
        String motorista = given().contentType(ContentType.JSON).body(Map.of("code", url.substring(url.indexOf('#') + 1)))
                .when().post("/v1/driver/session").then().extract().path("accessToken");
        String parada = given().auth().oauth2(motorista).when().get("/v1/driver/trip").then().extract().path("stops[0].id");
        String key = UUID.randomUUID().toString();
        given().auth().oauth2(motorista).header("Idempotency-Key", key).contentType(ContentType.JSON)
                .body(Map.of("stopId", parada, "type", "CONCLUIR", "latitude", -23.5, "longitude", -46.6, "accuracy", 10.0))
                .when().post("/v1/driver/actions").then().statusCode(200);
        return key;
    }

    @Transactional
    void envelhecer(String actionId, Duration idade) {
        entityManager.createNativeQuery("update driver_actions set received_at = :t where id = :id")
                .setParameter("t", Instant.now().minus(idade)).setParameter("id", UUID.fromString(actionId)).executeUpdate();
    }

    @Transactional
    Object coordenada(String actionId) {
        return entityManager.createNativeQuery("select latitude from driver_actions where id = :id")
                .setParameter("id", UUID.fromString(actionId)).getSingleResult();
    }

    @Transactional
    Object tipo(String actionId) {
        return entityManager.createNativeQuery("select type from driver_actions where id = :id")
                .setParameter("id", UUID.fromString(actionId)).getSingleResult();
    }
}
