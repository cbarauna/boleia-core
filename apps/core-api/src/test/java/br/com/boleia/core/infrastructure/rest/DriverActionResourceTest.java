package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.support.TestAuth;
import br.com.boleia.core.support.TestData;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class DriverActionResourceTest {

    /** Viagem: coleta da carga A, entrega da carga B, entrega da carga A. */
    private static final class Cenario {
        final String operador = TestAuth.newCompanyToken();
        final String cargaA = TestData.createShipment(operador);
        final String cargaB = TestData.createShipment(operador);
        final String trip = TestData.createTrip(operador, TestData.createDriver(operador, "Ana"));
        final String motorista;
        final List<String> paradas;

        Cenario() {
            TestData.setStops(operador, trip, List.of(
                    Map.of("shipmentId", cargaA, "type", "COLETA"),
                    Map.of("shipmentId", cargaB, "type", "ENTREGA"),
                    Map.of("shipmentId", cargaA, "type", "ENTREGA")), 200);
            String url = given().auth().oauth2(operador).when().post("/v1/trips/" + trip + "/driver-link")
                    .then().statusCode(201).extract().path("url");
            motorista = given().contentType(ContentType.JSON).body(Map.of("code", url.substring(url.indexOf('#') + 1)))
                    .when().post("/v1/driver/session").then().statusCode(200).extract().path("accessToken");
            paradas = given().auth().oauth2(motorista).when().get("/v1/driver/trip")
                    .then().statusCode(200).extract().path("stops.id");
        }

        ValidatableResponse acao(String key, int parada, String tipo, Map<String, Object> extra) {
            Map<String, Object> body = new HashMap<>(extra);
            body.put("stopId", paradas.get(parada));
            body.put("type", tipo);
            return given().auth().oauth2(motorista).header("Idempotency-Key", key)
                    .contentType(ContentType.JSON).body(body)
                    .when().post("/v1/driver/actions").then();
        }

        ValidatableResponse acao(int parada, String tipo, Map<String, Object> extra) {
            return acao(UUID.randomUUID().toString(), parada, tipo, extra);
        }

        String statusDaCarga(String id) {
            return given().auth().oauth2(operador).when().get("/v1/shipments/" + id).then().extract().path("status");
        }
    }

    @Test
    void fluxoCompletoDaViagemAteFinalizar() {
        Cenario c = new Cenario();

        // Primeira ação inicia a viagem; B (sem coleta nesta viagem) entra em rota; A espera a coleta.
        c.acao(0, "INICIAR", Map.of("latitude", -22.9, "longitude", -47.06, "accuracy", 12.0))
                .statusCode(200).body("tripStatus", equalTo("EM_ANDAMENTO"));
        assertStatus(c, "CRIADA", "EM_ROTA");

        c.acao(0, "CONCLUIR", Map.of()).statusCode(200).body("stopStatus", equalTo("CONCLUIDA"));
        assertStatus(c, "EM_ROTA", "EM_ROTA");

        c.acao(1, "CONCLUIR", Map.of("receiverName", "Maria Recebedora")).statusCode(200)
                .body("shipmentStatus", equalTo("ENTREGUE"));
        c.acao(2, "OCORRENCIA", Map.of("note", "Destinatário ausente")).statusCode(200)
                .body("stopStatus", equalTo("FALHOU")).body("shipmentStatus", equalTo("OCORRENCIA"));

        given().auth().oauth2(c.operador).when().post("/v1/trips/" + c.trip + "/finish")
                .then().statusCode(200).body("status", equalTo("FINALIZADA"));

        // Viagem finalizada: o motorista não registra mais nada.
        c.acao(1, "INICIAR", Map.of()).statusCode(409).body("outcome", equalTo("CONFLITO"));
    }

    @Test
    void reenvioComAMesmaChaveDevolveAMesmaRespostaSemAplicarDeNovo() {
        Cenario c = new Cenario();
        String key = UUID.randomUUID().toString();
        c.acao(key, 1, "CONCLUIR", Map.of()).statusCode(200).body("replayed", equalTo(false));
        c.acao(key, 1, "CONCLUIR", Map.of()).statusCode(200)
                .body("replayed", equalTo(true)).body("shipmentStatus", equalTo("ENTREGUE"));

        // Mesma chave em outra ação: recusada, sem guardar.
        c.acao(key, 2, "CONCLUIR", Map.of()).statusCode(409);
    }

    @Test
    void segundaBaixaNaMesmaParadaEConflitoEOReenvioDoConflitoTambemE409() {
        Cenario c = new Cenario();
        c.acao(1, "CONCLUIR", Map.of()).statusCode(200);
        String key = UUID.randomUUID().toString();
        c.acao(key, 1, "OCORRENCIA", Map.of("note", "tarde demais")).statusCode(409)
                .body("message", equalTo("A parada já foi registrada como CONCLUIDA"));
        c.acao(key, 1, "OCORRENCIA", Map.of("note", "tarde demais")).statusCode(409).body("replayed", equalTo(true));
    }

    @Test
    void entregaAntesDaColetaNaMesmaViagemEConflito() {
        Cenario c = new Cenario();
        // Parada 2 é a entrega de A, que ainda não foi coletada (parada 0).
        c.acao(2, "CONCLUIR", Map.of()).statusCode(409).body("outcome", equalTo("CONFLITO"));
    }

    @Test
    void acoesInvalidas() {
        Cenario c = new Cenario();
        c.acao(1, "OCORRENCIA", Map.of()).statusCode(422).body("message", equalTo("Informe o motivo da ocorrência"));

        given().auth().oauth2(c.motorista).header("Idempotency-Key", "nao-e-uuid").contentType(ContentType.JSON)
                .body(Map.of("stopId", c.paradas.get(0), "type", "INICIAR"))
                .when().post("/v1/driver/actions").then().statusCode(400);

        Cenario outra = new Cenario();
        given().auth().oauth2(c.motorista).header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(ContentType.JSON).body(Map.of("stopId", outra.paradas.get(0), "type", "INICIAR"))
                .when().post("/v1/driver/actions").then().statusCode(422);
    }

    @Test
    void coletaQueNaoDeuDeixaACargaDisponivelParaNovaColeta() {
        Cenario c = new Cenario();
        c.acao(0, "OCORRENCIA", Map.of("note", "Galpão fechado")).statusCode(200).body("stopStatus", equalTo("FALHOU"));
        org.junit.jupiter.api.Assertions.assertEquals("CRIADA", c.statusDaCarga(c.cargaA));
    }

    private static void assertStatus(Cenario c, String a, String b) {
        org.junit.jupiter.api.Assertions.assertEquals(a, c.statusDaCarga(c.cargaA), "carga A");
        org.junit.jupiter.api.Assertions.assertEquals(b, c.statusDaCarga(c.cargaB), "carga B");
    }
}
