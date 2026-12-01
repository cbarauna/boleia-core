package br.com.boleia.core.infrastructure.rest;

import br.com.boleia.core.support.TestAuth;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasKey;

@QuarkusTest
class UserResourceTest {

    private static final String SENHA_INICIAL = "senha-inicial-123";

    @Test
    void donoCriaOperadorQueFazLoginMasNaoCriaUsuarios() {
        String tokenDono = TestAuth.newCompanyToken();
        String emailOperador = TestAuth.uniqueEmail();

        given().auth().oauth2(tokenDono).contentType(ContentType.JSON)
                .body(Map.of("name", "Olga Operadora", "email", emailOperador, "initialPassword", SENHA_INICIAL))
                .when().post("/v1/users")
                .then().statusCode(201).body("role", equalTo("OPERADOR")).body("$", not(hasKey("passwordHash")));

        String tokenOperador = login(emailOperador, SENHA_INICIAL);

        // Operador vê a equipe e trabalha nos cadastros, mas não cria usuários.
        given().auth().oauth2(tokenOperador).when().get("/v1/users")
                .then().statusCode(200).body("role", containsInAnyOrder("DONO", "OPERADOR"));
        given().auth().oauth2(tokenOperador).contentType(ContentType.JSON)
                .body(Map.of("name", "X", "email", TestAuth.uniqueEmail(), "initialPassword", SENHA_INICIAL))
                .when().post("/v1/users")
                .then().statusCode(403);
        given().auth().oauth2(tokenOperador).contentType(ContentType.JSON).body(Map.of("name", "Cliente"))
                .when().post("/v1/customers")
                .then().statusCode(201);
    }

    @Test
    void planoGratisPermiteSoDoisUsuarios() {
        String tokenDono = TestAuth.newCompanyToken();
        criarUsuario(tokenDono).statusCode(201);
        criarUsuario(tokenDono).statusCode(403).body("error", equalTo("O plano Grátis permite até 2 usuários no escritório"));
        given().auth().oauth2(tokenDono).when().get("/v1/users").then().body("$", hasSize(2));
    }

    @Test
    void equipeDeOutraEmpresaNaoAparece() {
        String tokenA = TestAuth.newCompanyToken();
        criarUsuario(tokenA).statusCode(201);
        String tokenB = TestAuth.newCompanyToken();
        given().auth().oauth2(tokenB).when().get("/v1/users").then().body("$", hasSize(1));
    }

    @Test
    void trocaDeSenhaExigeASenhaAtual() {
        String email = TestAuth.uniqueEmail();
        String token = TestAuth.signUp(email).accessToken();

        given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("currentPassword", "errada-123456", "newPassword", "nova-senha-456"))
                .when().put("/v1/auth/password")
                .then().statusCode(400).body("error", equalTo("Senha atual não confere"));

        given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("currentPassword", TestAuth.PASSWORD, "newPassword", "nova-senha-456"))
                .when().put("/v1/auth/password")
                .then().statusCode(204);

        login(email, "nova-senha-456");
        given().contentType(ContentType.JSON).body(Map.of("email", email, "password", TestAuth.PASSWORD))
                .when().post("/v1/auth/login").then().statusCode(401);
    }

    private static io.restassured.response.ValidatableResponse criarUsuario(String tokenDono) {
        return given().auth().oauth2(tokenDono).contentType(ContentType.JSON)
                .body(Map.of("name", "Operador", "email", TestAuth.uniqueEmail(), "initialPassword", SENHA_INICIAL))
                .when().post("/v1/users").then();
    }

    private static String login(String email, String senha) {
        return given().contentType(ContentType.JSON).body(Map.of("email", email, "password", senha))
                .when().post("/v1/auth/login")
                .then().statusCode(200).extract().path("accessToken");
    }
}
