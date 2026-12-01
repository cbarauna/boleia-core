package br.com.boleia.core.support;

import io.restassured.http.ContentType;

import java.util.Map;

import static io.restassured.RestAssured.given;

/** Cadastra pela API o que uma entrega precisa: cliente, origem e destino. */
public final class TestData {

    private TestData() {
    }

    public static String createCustomer(String token, String name) {
        return given()
                .auth().oauth2(token)
                .contentType(ContentType.JSON)
                .body(Map.of("name", name))
                .when()
                .post("/v1/customers")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    public static String createPlace(String token, String city) {
        return given()
                .auth().oauth2(token)
                .contentType(ContentType.JSON)
                .body(Map.of("zipCode", "13010-000", "street", "Rua das Flores", "number", "100",
                        "city", city, "state", "SP"))
                .when()
                .post("/v1/places")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
    }

    /** Corpo de criação de entrega com cliente e locais recém-cadastrados na empresa do token. */
    public static String shipmentBody(String token) {
        return """
                {"customerId":"%s","originPlaceId":"%s","destinationPlaceId":"%s","packages":1,"weightKg":1}
                """.formatted(createCustomer(token, "Cliente Teste"), createPlace(token, "Campinas"),
                createPlace(token, "Sorocaba"));
    }
}
