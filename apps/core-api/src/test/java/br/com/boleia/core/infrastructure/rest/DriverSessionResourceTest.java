package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.support.TestAuth;
import br.com.boleia.core.support.TestData;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;

@QuarkusTest
class DriverSessionResourceTest {

    /** Viagem com uma entrega e o código do link gerado pelo operador. */
    private record Cenario(String tokenOperador, String tripId, String code) {
    }

    private static Cenario cenario() {
        String token = TestAuth.newCompanyToken();
        String trip = TestData.createTrip(token, TestData.createDriver(token, "Ana Motorista"));
        TestData.setStops(token, trip, List.of(Map.of("shipmentId", TestData.createShipment(token), "type", "ENTREGA")), 200);
        String url = given().auth().oauth2(token).when().post("/v1/trips/" + trip + "/driver-link")
                .then().statusCode(201)
                .header("Cache-Control", "no-store")
                .body("url", containsString("#"))
                .extract().path("url");
        return new Cenario(token, trip, url.substring(url.indexOf('#') + 1));
    }

    private static String trocar(String code, int expected) {
        return given().contentType(ContentType.JSON).body(Map.of("code", code))
                .when().post("/v1/driver/session")
                .then().statusCode(expected)
                .extract().path("accessToken");
    }

    @Test
    void motoristaTrocaOCodigoEVeAsParadasDaViagem() {
        Cenario c = cenario();
        String tokenMotorista = trocar(c.code(), 200);

        given().auth().oauth2(tokenMotorista).when().get("/v1/driver/trip")
                .then().statusCode(200)
                .body("id", equalTo(c.tripId()))
                .body("stops.type", contains("ENTREGA"))
                .body("stops[0].customerName", equalTo("Cliente Teste"))
                .body("stops[0].address", containsString("Sorocaba/SP"))
                .body("stops[0].trackingCode", not(equalTo(null)));
    }

    @Test
    void tokenDoMotoristaNaoAbreRotasDoEscritorioENemOContrario() {
        Cenario c = cenario();
        String tokenMotorista = trocar(c.code(), 200);

        given().auth().oauth2(tokenMotorista).when().get("/v1/shipments").then().statusCode(403);
        given().auth().oauth2(tokenMotorista).when().get("/v1/trips/" + c.tripId()).then().statusCode(403);
        given().auth().oauth2(tokenMotorista).when().get("/v1/auth/me").then().statusCode(403);
        given().auth().oauth2(c.tokenOperador()).when().get("/v1/driver/trip").then().statusCode(403);
    }

    @Test
    void renovaEnquantoOLinkValeERecusaDepoisDeRevogado() {
        Cenario c = cenario();
        String tokenMotorista = trocar(c.code(), 200);

        String renovado = given().auth().oauth2(tokenMotorista).when().post("/v1/driver/session/refresh")
                .then().statusCode(200).extract().path("accessToken");

        given().auth().oauth2(c.tokenOperador()).when().delete("/v1/trips/" + c.tripId() + "/driver-link")
                .then().statusCode(200).body("revoked", equalTo(1));

        given().auth().oauth2(renovado).when().post("/v1/driver/session/refresh").then().statusCode(401);
        trocar(c.code(), 401);
        // O token já emitido segue válido até expirar (no máximo 15 minutos): é o custo aceito no ADR-006.
        given().auth().oauth2(renovado).when().get("/v1/driver/trip").then().statusCode(200);
    }

    @Test
    void codigoInventadoRecebe401() {
        trocar("codigo-que-nao-existe-aaaaaaaaaaaaaaaaaaaaaaaaa", 401);
    }
}
