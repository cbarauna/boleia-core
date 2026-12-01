package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.support.TestAuth;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

@QuarkusTest
class CustomerResourceTest {

    @Test
    void cadastraClienteComCnpjAlfanumericoEBuscaPorNomeEDocumento() {
        String token = TestAuth.newCompanyToken();
        String id = criar(token, Map.of("name", "Distribuidora Sol", "document", "12ABC34501DE35",
                "email", "Logistica@Sol.com.br", "phone", "(19) 99999-0000"))
                .statusCode(201)
                .body("document", equalTo("12.ABC.345/01DE-35"))
                .body("documentType", equalTo("CNPJ"))
                .body("email", equalTo("logistica@sol.com.br"))
                .body("phone", equalTo("19999990000"))
                .extract().path("id");
        criar(token, Map.of("name", "Mercado Lua")).statusCode(201);

        given().auth().oauth2(token).queryParam("q", "sol").when().get("/v1/customers")
                .then().statusCode(200).body("id", contains(id));
        given().auth().oauth2(token).queryParam("q", "12.ABC.345/01DE-35").when().get("/v1/customers")
                .then().statusCode(200).body("id", contains(id));
        given().auth().oauth2(token).when().get("/v1/customers")
                .then().statusCode(200).body("name", contains("Distribuidora Sol", "Mercado Lua"));
    }

    @Test
    void documentoRepetidoNaMesmaEmpresaRecebe409MasEmOutraEmpresaPode() {
        String tokenA = TestAuth.newCompanyToken();
        criar(tokenA, Map.of("name", "Cliente 1", "document", "529.982.247-25")).statusCode(201);
        criar(tokenA, Map.of("name", "Cliente 2", "document", "52998224725")).statusCode(409);

        String tokenB = TestAuth.newCompanyToken();
        criar(tokenB, Map.of("name", "Cliente da B", "document", "529.982.247-25")).statusCode(201);
    }

    @Test
    void documentoInvalidoRecebe400() {
        criar(TestAuth.newCompanyToken(), Map.of("name", "X", "document", "529.982.247-24"))
                .statusCode(400)
                .body("error", equalTo("CPF inválido"));
    }

    @Test
    void outraEmpresaNaoLeNemAlteraOCliente() {
        String tokenA = TestAuth.newCompanyToken();
        String id = criar(tokenA, Map.of("name", "Só da A")).statusCode(201).extract().path("id");

        String tokenB = TestAuth.newCompanyToken();
        given().auth().oauth2(tokenB).when().get("/v1/customers/" + id).then().statusCode(404);
        given().auth().oauth2(tokenB).contentType(ContentType.JSON).body(Map.of("name", "Invadido"))
                .when().put("/v1/customers/" + id).then().statusCode(404);
        given().auth().oauth2(tokenB).when().get("/v1/customers").then().body("$", hasSize(0));

        given().auth().oauth2(tokenA).when().get("/v1/customers/" + id).then().body("name", equalTo("Só da A"));
    }

    @Test
    void atualizaCliente() {
        String token = TestAuth.newCompanyToken();
        String id = criar(token, Map.of("name", "Nome antigo")).extract().path("id");
        given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("name", "Nome novo", "document", "11222333000181"))
                .when().put("/v1/customers/" + id)
                .then().statusCode(200).body("name", equalTo("Nome novo")).body("documentType", equalTo("CNPJ"));
    }

    private static io.restassured.response.ValidatableResponse criar(String token, Map<String, String> body) {
        return given().auth().oauth2(token).contentType(ContentType.JSON).body(body)
                .when().post("/v1/customers").then();
    }
}
