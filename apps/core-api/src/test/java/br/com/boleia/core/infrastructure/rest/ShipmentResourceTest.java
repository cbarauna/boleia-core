package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.support.TestAuth;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;

@QuarkusTest
class ShipmentResourceTest {

    @Test
    void criaEListaEntregasComIsolamentoEntreEmpresas() {
        String tokenA = TestAuth.newCompanyToken();
        String tokenB = TestAuth.newCompanyToken();

        String body = """
                {
                  "customerId": "%s",
                  "originPlaceId": "%s",
                  "destinationPlaceId": "%s",
                  "expectedDeliveryAt": "2026-12-02T18:00:00Z",
                  "packages": 2,
                  "weightKg": 15.5,
                  "invoiceNumber": "NF-500"
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

        String createdId = given()
                .auth().oauth2(tokenA)
                .contentType(ContentType.JSON)
                .body(body)
                .when()
                .post("/v1/shipments")
                .then()
                .statusCode(201)
                .body("status", equalTo("CRIADA"))
                .body("trackingCode", startsWith("BOL-"))
                .extract()
                .path("id");

        given()
                .auth().oauth2(tokenA)
                .when()
                .get("/v1/shipments/" + createdId)
                .then()
                .statusCode(200)
                .body("invoiceNumber", equalTo("NF-500"));

        given()
                .auth().oauth2(tokenB)
                .when()
                .get("/v1/shipments/" + createdId)
                .then()
                .statusCode(404);
    }

    @Test
    void semTokenRecebe401() {
        given().when().get("/v1/shipments").then().statusCode(401);
    }

    @Test
    void tokenAdulteradoRecebe401() {
        String token = TestAuth.newCompanyToken();
        // Troca um caractere no meio da assinatura. O último não serve: em base64url ele
        // carrega bits de preenchimento que o decodificador ignora.
        int pos = token.length() - 20;
        char trocado = token.charAt(pos) == 'A' ? 'B' : 'A';
        String adulterado = token.substring(0, pos) + trocado + token.substring(pos + 1);
        given().auth().oauth2(adulterado).when().get("/v1/shipments").then().statusCode(401);
    }

    @Test
    void cabecalhoXCompanyIdNaoTrocaAEmpresa() {
        TestAuth.Session vitima = TestAuth.signUp(TestAuth.uniqueEmail());
        String idDaVitima = criarEntrega(vitima.accessToken());

        // O atacante tem token próprio e tenta se passar pela empresa da vítima.
        String tokenAtacante = TestAuth.newCompanyToken();
        given()
                .auth().oauth2(tokenAtacante)
                .header("X-Company-Id", vitima.companyId().toString())
                .when()
                .get("/v1/shipments/" + idDaVitima)
                .then()
                .statusCode(404);
    }

    private static String criarEntrega(String token) {
        return given()
                .auth().oauth2(token)
                .contentType(ContentType.JSON)
                .body("""
                        {"customerId":"%s","originPlaceId":"%s","destinationPlaceId":"%s","packages":1,"weightKg":1}
                        """.formatted(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()))
                .when()
                .post("/v1/shipments")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }
}
