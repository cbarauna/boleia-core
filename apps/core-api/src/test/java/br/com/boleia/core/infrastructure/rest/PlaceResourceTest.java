package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.support.TestAuth;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class PlaceResourceTest {

    private static Map<String, Object> endereco() {
        Map<String, Object> body = new HashMap<>();
        body.put("label", "CD Campinas");
        body.put("zipCode", "13010-000");
        body.put("street", "Rua das Flores");
        body.put("city", "Campinas");
        body.put("state", "sp");
        return body;
    }

    @Test
    void cadastraLocalNormalizandoCepUfENumero() {
        String token = TestAuth.newCompanyToken();
        String id = criar(token, endereco())
                .statusCode(201)
                .body("zipCode", equalTo("13010-000"))
                .body("state", equalTo("SP"))
                .body("number", equalTo("S/N"))
                .extract().path("id");

        given().auth().oauth2(token).queryParam("q", "13010000").when().get("/v1/places")
                .then().statusCode(200).body("id", contains(id));
        given().auth().oauth2(token).queryParam("q", "campinas").when().get("/v1/places")
                .then().statusCode(200).body("id", contains(id));
    }

    @Test
    void recusaCepUfECoordenadasInvalidos() {
        String token = TestAuth.newCompanyToken();

        Map<String, Object> cep = endereco();
        cep.put("zipCode", "1301");
        criar(token, cep).statusCode(400).body("error", equalTo("CEP deve ter 8 dígitos"));

        Map<String, Object> uf = endereco();
        uf.put("state", "XX");
        criar(token, uf).statusCode(400).body("error", equalTo("UF inválida: XX"));

        Map<String, Object> soLatitude = endereco();
        soLatitude.put("latitude", -22.9);
        criar(token, soLatitude).statusCode(400);
    }

    @Test
    void outraEmpresaNaoLeNemAlteraOLocal() {
        String tokenA = TestAuth.newCompanyToken();
        String id = criar(tokenA, endereco()).extract().path("id");

        String tokenB = TestAuth.newCompanyToken();
        given().auth().oauth2(tokenB).when().get("/v1/places/" + id).then().statusCode(404);
        given().auth().oauth2(tokenB).contentType(ContentType.JSON).body(endereco())
                .when().put("/v1/places/" + id).then().statusCode(404);
    }

    private static ValidatableResponse criar(String token, Map<String, Object> body) {
        return given().auth().oauth2(token).contentType(ContentType.JSON).body(body)
                .when().post("/v1/places").then();
    }
}
