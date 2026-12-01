package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.support.TestAuth;
import br.com.boleia.core.support.TestData;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

@QuarkusTest
class TripResourceTest {

    @Test
    void montaViagemComColetaEEntregaNaOrdemInformada() {
        String token = TestAuth.newCompanyToken();
        String trip = TestData.createTrip(token, TestData.createDriver(token, "Ana"));
        String carga1 = TestData.createShipment(token);
        String carga2 = TestData.createShipment(token);

        TestData.setStops(token, trip, List.of(
                Map.of("shipmentId", carga1, "type", "COLETA"),
                Map.of("shipmentId", carga2, "type", "ENTREGA"),
                Map.of("shipmentId", carga1, "type", "ENTREGA")), 200);

        given().auth().oauth2(token).when().get("/v1/trips/" + trip)
                .then().statusCode(200)
                .body("status", equalTo("PLANEJADA"))
                .body("stops.sequence", contains(1, 2, 3))
                .body("stops.type", contains("COLETA", "ENTREGA", "ENTREGA"))
                .body("stops.shipmentId", contains(carga1, carga2, carga1));

        given().auth().oauth2(token).queryParam("date", LocalDate.now().plusDays(1).toString())
                .when().get("/v1/trips").then().statusCode(200).body("id", contains(trip));
    }

    @Test
    void coletaDepoisDaEntregaRecebe400() {
        String token = TestAuth.newCompanyToken();
        String trip = TestData.createTrip(token, TestData.createDriver(token, "Ana"));
        String carga = TestData.createShipment(token);
        TestData.setStops(token, trip, List.of(
                Map.of("shipmentId", carga, "type", "ENTREGA"),
                Map.of("shipmentId", carga, "type", "COLETA")), 400);
    }

    @Test
    void mesmaEntregaNaoEntraEmDuasViagensAbertas() {
        String token = TestAuth.newCompanyToken();
        String driver = TestData.createDriver(token, "Ana");
        String carga = TestData.createShipment(token);
        TestData.setStops(token, TestData.createTrip(token, driver),
                List.of(Map.of("shipmentId", carga, "type", "ENTREGA")), 200);
        TestData.setStops(token, TestData.createTrip(token, driver),
                List.of(Map.of("shipmentId", carga, "type", "ENTREGA")), 409);
    }

    @Test
    void naoUsaMotoristaNemEntregaDeOutraEmpresa() {
        String tokenA = TestAuth.newCompanyToken();
        String tokenB = TestAuth.newCompanyToken();

        given().auth().oauth2(tokenA).contentType(ContentType.JSON)
                .body(Map.of("driverId", TestData.createDriver(tokenB, "Da B"), "plannedDate", "2026-12-10"))
                .when().post("/v1/trips").then().statusCode(422);

        String trip = TestData.createTrip(tokenA, TestData.createDriver(tokenA, "Da A"));
        TestData.setStops(tokenA, trip, List.of(Map.of("shipmentId", TestData.createShipment(tokenB), "type", "ENTREGA")), 422);

        given().auth().oauth2(tokenB).when().get("/v1/trips/" + trip).then().statusCode(404);
        given().auth().oauth2(tokenB).when().get("/v1/trips").then().body("$", hasSize(0));
    }

    @Test
    void viagemPlanejadaNaoPodeSerFinalizada() {
        String token = TestAuth.newCompanyToken();
        String trip = TestData.createTrip(token, TestData.createDriver(token, "Ana"));
        given().auth().oauth2(token).when().post("/v1/trips/" + trip + "/finish")
                .then().statusCode(409);
    }
}
