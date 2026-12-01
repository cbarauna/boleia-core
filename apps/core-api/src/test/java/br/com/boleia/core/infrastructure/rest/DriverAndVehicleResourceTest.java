package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.support.TestAuth;
import br.com.boleia.core.support.TestData;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class DriverAndVehicleResourceTest {

    @Test
    void cadastraMotoristaENormalizaCelular() {
        String token = TestAuth.newCompanyToken();
        given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("name", "João Agregado", "phone", "(11) 98888-7777", "type", "AGREGADO"))
                .when().post("/v1/drivers")
                .then().statusCode(201).body("phone", equalTo("11988887777")).body("type", equalTo("AGREGADO"));

        given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("name", "Sem tipo", "phone", "11988887777"))
                .when().post("/v1/drivers")
                .then().statusCode(400);
    }

    @Test
    void planoGratisPermiteCincoMotoristas() {
        String token = TestAuth.newCompanyToken();
        for (int i = 1; i <= 5; i++) {
            TestData.createDriver(token, "Motorista " + i);
        }
        given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("name", "Sexto", "phone", "11988887777", "type", "PROPRIO"))
                .when().post("/v1/drivers")
                .then().statusCode(403).body("error", equalTo("O plano Grátis permite até 5 motoristas"));
    }

    @Test
    void motoristaDeOutraEmpresaNaoAparece() {
        String id = TestData.createDriver(TestAuth.newCompanyToken(), "Da empresa A");
        given().auth().oauth2(TestAuth.newCompanyToken()).when().get("/v1/drivers/" + id).then().statusCode(404);
    }

    @Test
    void placaMercosulEAntigaNormalizadasEUnicasNaEmpresa() {
        String token = TestAuth.newCompanyToken();
        given().auth().oauth2(token).contentType(ContentType.JSON).body(Map.of("plate", "abc-1d23", "type", "VUC"))
                .when().post("/v1/vehicles").then().statusCode(201).body("plate", equalTo("ABC1D23"));
        given().auth().oauth2(token).contentType(ContentType.JSON).body(Map.of("plate", "ABC1D23", "type", "TOCO"))
                .when().post("/v1/vehicles").then().statusCode(409);
        given().auth().oauth2(token).contentType(ContentType.JSON).body(Map.of("plate", "XYZ-9876", "type", "TRUCK"))
                .when().post("/v1/vehicles").then().statusCode(201).body("plate", equalTo("XYZ9876"));
        given().auth().oauth2(token).contentType(ContentType.JSON).body(Map.of("plate", "12-ABC", "type", "VAN"))
                .when().post("/v1/vehicles").then().statusCode(400);

        // Outra empresa pode ter a mesma placa (troca de dono do veículo, agregado em duas transportadoras).
        given().auth().oauth2(TestAuth.newCompanyToken()).contentType(ContentType.JSON)
                .body(Map.of("plate", "ABC1D23", "type", "VUC"))
                .when().post("/v1/vehicles").then().statusCode(201);
    }
}
