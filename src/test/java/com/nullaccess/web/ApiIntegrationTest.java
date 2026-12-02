package com.nullaccess.web;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiIntegrationTest {

    private static final String CONFIG = """
            {
              "startingHearts": 3,
              "turnSeconds": 20,
              "years": [1, 2, 3],
              "semesters": [1, 2],
              "modules": [],
              "difficultyMin": 1,
              "difficultyMax": 4,
              "allowRepeats": false,
              "powerUpsEnabled": true,
              "spectateEliminated": true,
              "hostCanSkip": true
            }
            """;

    @Autowired
    private TestRestTemplate rest;

    private HttpEntity<String> json(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    private ResponseEntity<JsonNode> createRoom(String hostName) {
        String body = "{\"hostName\":\"" + hostName + "\",\"config\":" + CONFIG + "}";
        return rest.postForEntity("/api/rooms", json(body), JsonNode.class);
    }

    @Test
    void healthReportsTheBankAndProtocol() {
        ResponseEntity<JsonNode> response = rest.getForEntity("/api/health", JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = response.getBody();
        assertThat(body.path("status").asText()).isEqualTo("ok");
        assertThat(body.path("game").asText()).isEqualTo("NULL//ACCESS");
        assertThat(body.path("protocolVersion").asInt()).isEqualTo(1);
        assertThat(body.path("questions").asInt()).isEqualTo(140);
        assertThat(body.path("modules").asInt()).isEqualTo(33);
        assertThat(body.path("mode").asText()).isEqualTo("LAN-only");
    }

    @Test
    void curriculumListsEveryModuleWithCounts() {
        ResponseEntity<JsonNode> response = rest.getForEntity("/api/curriculum", JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = response.getBody();
        assertThat(body.path("totalQuestions").asInt()).isEqualTo(140);
        assertThat(body.path("modules")).hasSize(33);
        assertThat(body.path("modules").get(0).path("id").asText()).isNotBlank();
        assertThat(body.path("modules").get(0).path("questionCount").asInt()).isPositive();
    }

    @Test
    void creatingARoomReturnsASessionGrant() {
        ResponseEntity<JsonNode> response = createRoom("NIGHT SHIFT");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode body = response.getBody();
        assertThat(body.path("token").asText()).isNotBlank();
        assertThat(body.path("playerId").asText()).startsWith("p_");
        assertThat(body.path("wsPath").asText()).isEqualTo("/ws");
        assertThat(body.path("room").path("code").asText()).matches("[A-HJ-NP-Z2-9]{4}");
        assertThat(body.path("room").path("phase").asText()).isEqualTo("LOBBY");
        assertThat(body.path("room").path("players")).hasSize(1);
        assertThat(body.path("room").path("players").get(0).path("ready").asBoolean()).isTrue();
        assertThat(body.path("room").path("turn").isNull()).isTrue();
    }

    @Test
    void aGuestCanJoinALobby() {
        JsonNode created = createRoom("HOST").getBody();
        String code = created.path("room").path("code").asText();

        ResponseEntity<JsonNode> response = rest.postForEntity(
                "/api/rooms/" + code + "/join", json("{\"name\":\"GUEST\"}"), JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("room").path("players")).hasSize(2);
    }

    @Test
    void joiningWithADuplicateNameIsRejected() {
        JsonNode created = createRoom("HOST").getBody();
        String code = created.path("room").path("code").asText();

        ResponseEntity<JsonNode> response = rest.postForEntity(
                "/api/rooms/" + code + "/join", json("{\"name\":\"host\"}"), JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().path("error").path("code").asText()).isEqualTo("NAME_TAKEN");
    }

    @Test
    void invalidNamesAndConfigsAreRejected() {
        ResponseEntity<JsonNode> badName = createRoom("A");
        assertThat(badName.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(badName.getBody().path("error").path("code").asText()).isEqualTo("INVALID_NAME");

        String badConfig = "{\"hostName\":\"HOST\",\"config\":{\"startingHearts\":9,"
                + "\"turnSeconds\":20,\"years\":[1],\"semesters\":[1],\"difficultyMin\":1,\"difficultyMax\":4}}";
        ResponseEntity<JsonNode> response = rest.postForEntity("/api/rooms", json(badConfig), JsonNode.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().path("error").path("code").asText()).isEqualTo("INVALID_CONFIG");
    }

    @Test
    void startingWithoutASessionTokenIsForbidden() {
        JsonNode created = createRoom("HOST").getBody();
        String code = created.path("room").path("code").asText();

        ResponseEntity<JsonNode> response = rest.postForEntity(
                "/api/rooms/" + code + "/start", json("{}"), JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().path("error").path("code").asText()).isEqualTo("MISSING_SESSION");
    }

    @Test
    void onlyTheHostCanStartTheMatch() {
        JsonNode created = createRoom("HOST").getBody();
        String code = created.path("room").path("code").asText();
        JsonNode guest = rest.postForEntity("/api/rooms/" + code + "/join",
                json("{\"name\":\"GUEST\"}"), JsonNode.class).getBody();

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Session-Token", guest.path("token").asText());
        ResponseEntity<JsonNode> response = rest.exchange("/api/rooms/" + code + "/start",
                HttpMethod.POST, new HttpEntity<>("{}", headers), JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().path("error").path("code").asText()).isEqualTo("HOST_ONLY");
    }

    @Test
    void unknownRoomsReturnNotFound() {
        ResponseEntity<JsonNode> response = rest.getForEntity("/api/rooms/ZZZZ", JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().path("error").path("code").asText()).isEqualTo("NOT_FOUND");
    }

    @Test
    void indexIsServedWithLockedDownHeaders() {
        ResponseEntity<String> response = rest.getForEntity("/", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("NULL//ACCESS");
        assertThat(response.getHeaders().getFirst("Content-Security-Policy"))
                .contains("default-src 'self'")
                .contains("script-src 'self'")
                .contains("frame-ancestors 'none'");
        assertThat(response.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(response.getHeaders().getFirst("X-Frame-Options")).isEqualTo("DENY");
        assertThat(response.getHeaders().getFirst("Referrer-Policy")).isEqualTo("no-referrer");
    }

    @Test
    void lanInfoExposesOnlyUrls() {
        ResponseEntity<JsonNode> response = rest.getForEntity("/api/lan-info", JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("mode").asText()).isEqualTo("LAN-only");
        assertThat(response.getBody().path("primaryUrl").asText()).startsWith("http://");
    }
}
