package br.com.boleia.core.support;

import io.restassured.http.ContentType;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;

/** Cria uma empresa nova pelo endpoint público e devolve o token do dono. */
public final class TestAuth {

    public static final String PASSWORD = "senha-forte-123";

    private TestAuth() {
    }

    public static String newCompanyToken() {
        return signUp(uniqueEmail()).accessToken();
    }

    public static String uniqueEmail() {
        return "dono-" + UUID.randomUUID() + "@exemplo.com.br";
    }

    public static Session signUp(String email) {
        Map<String, Object> body = given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "companyName", "Transportadora Teste",
                        "name", "Dona Teste",
                        "email", email,
                        "password", PASSWORD))
                .when()
                .post("/v1/auth/signup")
                .then()
                .statusCode(201)
                .extract()
                .as(Map.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> user = (Map<String, Object>) body.get("user");
        return new Session((String) body.get("accessToken"), UUID.fromString((String) user.get("companyId")));
    }

    public record Session(String accessToken, UUID companyId) {
    }
}
