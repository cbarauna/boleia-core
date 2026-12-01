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

    public static String createDriver(String token, String name) {
        return given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("name", name, "phone", "(11) 98888-7777", "type", "AGREGADO"))
                .when().post("/v1/drivers")
                .then().statusCode(201).extract().path("id");
    }

    public static String createShipment(String token) {
        return given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(shipmentBody(token))
                .when().post("/v1/shipments")
                .then().statusCode(201).extract().path("id");
    }

    /** Viagem planejada para amanhã, com o motorista informado. */
    public static String createTrip(String token, String driverId) {
        return given().auth().oauth2(token).contentType(ContentType.JSON)
                .body(Map.of("driverId", driverId, "plannedDate", java.time.LocalDate.now().plusDays(1).toString()))
                .when().post("/v1/trips")
                .then().statusCode(201).extract().path("id");
    }

    public static void setStops(String token, String tripId, java.util.List<Map<String, String>> stops, int expectedStatus) {
        given().auth().oauth2(token).contentType(ContentType.JSON).body(stops)
                .when().put("/v1/trips/" + tripId + "/stops")
                .then().statusCode(expectedStatus);
    }
}
