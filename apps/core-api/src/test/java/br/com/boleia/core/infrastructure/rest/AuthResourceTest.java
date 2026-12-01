package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.support.TestAuth;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;

@QuarkusTest
class AuthResourceTest {

    @Test
    void cadastroCriaEmpresaEDonoEDevolveToken() {
        String email = TestAuth.uniqueEmail();
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("companyName", "Transportes Rápidos", "name", "Ana",
                        "email", email, "password", TestAuth.PASSWORD))
                .when()
                .post("/v1/auth/signup")
                .then()
                .statusCode(201)
                .body("tokenType", equalTo("Bearer"))
                .body("accessToken", not(emptyOrNullString()))
                .body("user.role", equalTo("DONO"))
                .body("user.email", equalTo(email))
                .body("user.companyName", equalTo("Transportes Rápidos"))
                .body("user.companyId", not(emptyOrNullString()));
    }

    @Test
    void loginComSenhaCertaDevolveTokenQueFuncionaNoMe() {
        String email = TestAuth.uniqueEmail();
        TestAuth.Session cadastro = TestAuth.signUp(email);

        String token = given()
                .contentType(ContentType.JSON)
                // E-mail em maiúsculas: o login não diferencia.
                .body(Map.of("email", email.toUpperCase(), "password", TestAuth.PASSWORD))
                .when()
                .post("/v1/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .path("accessToken");

        given()
                .auth().oauth2(token)
                .when()
                .get("/v1/auth/me")
                .then()
                .statusCode(200)
                .body("email", equalTo(email))
                .body("role", equalTo("DONO"))
                .body("companyId", equalTo(cadastro.companyId().toString()));
    }

    @Test
    void senhaErradaEEmailInexistenteRecebemA401Igual() {
        String email = TestAuth.uniqueEmail();
        TestAuth.signUp(email);

        for (Map<String, String> tentativa : new Map[]{
                Map.of("email", email, "password", "senha-errada-123"),
                Map.of("email", TestAuth.uniqueEmail(), "password", TestAuth.PASSWORD)}) {
            given()
                    .contentType(ContentType.JSON)
                    .body(tentativa)
                    .when()
                    .post("/v1/auth/login")
                    .then()
                    .statusCode(401)
                    .body("error", equalTo("E-mail ou senha inválidos"));
        }
    }

    @Test
    void emailRepetidoRecebe409() {
        String email = TestAuth.uniqueEmail();
        TestAuth.signUp(email);
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("companyName", "Outra", "name", "Bruno", "email", email.toUpperCase(),
                        "password", TestAuth.PASSWORD))
                .when()
                .post("/v1/auth/signup")
                .then()
                .statusCode(409);
    }

    @Test
    void senhaCurtaOuLongaDemaisRecebe400() {
        for (String senha : new String[]{"curta", "x".repeat(73)}) {
            given()
                    .contentType(ContentType.JSON)
                    .body(Map.of("companyName", "Empresa", "name", "Caio", "email", TestAuth.uniqueEmail(),
                            "password", senha))
                    .when()
                    .post("/v1/auth/signup")
                    .then()
                    .statusCode(400);
        }
    }

    @Test
    void meSemTokenRecebe401() {
        given().when().get("/v1/auth/me").then().statusCode(401);
    }
}
