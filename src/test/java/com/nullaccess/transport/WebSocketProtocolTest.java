package com.nullaccess.transport;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercises the raw JSON WebSocket protocol end to end against the real server:
 * handshake, session attachment, heartbeat and error envelopes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketProtocolTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper mapper;

    private static final class QueueHandler extends TextWebSocketHandler {
        private final ObjectMapper mapper;
        private final BlockingQueue<JsonNode> messages = new LinkedBlockingQueue<>();

        private QueueHandler(ObjectMapper mapper) {
            this.mapper = mapper;
        }

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
            messages.add(mapper.readTree(message.getPayload()));
        }
    }

    private JsonNode await(QueueHandler handler, String type) throws InterruptedException {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            JsonNode message = handler.messages.poll(100, TimeUnit.MILLISECONDS);
            if (message != null && type.equals(message.path("type").asText())) {
                return message;
            }
        }
        throw new AssertionError("Timed out waiting for " + type);
    }

    private WebSocketSession connect(QueueHandler handler) throws Exception {
        StandardWebSocketClient client = new StandardWebSocketClient();
        return client.execute(handler, "ws://localhost:" + port + "/ws")
                .get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    private String createRoomToken() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String body = """
                {"hostName":"SOCKET HOST","config":{"startingHearts":3,"turnSeconds":20,
                "years":[1,2,3],"semesters":[1,2],"modules":[],"difficultyMin":1,"difficultyMax":4,
                "allowRepeats":false,"powerUpsEnabled":true,"spectateEliminated":true,"hostCanSkip":true}}
                """;
        return rest.postForEntity("/api/rooms", new HttpEntity<>(body, headers), JsonNode.class)
                .getBody().path("token").asText();
    }

    private void send(WebSocketSession session, String json) throws Exception {
        session.sendMessage(new TextMessage(json));
    }

    @Test
    void helloAttachesTheSessionAndPingAnswers() throws Exception {
        String token = createRoomToken();
        QueueHandler handler = new QueueHandler(mapper);
        WebSocketSession session = connect(handler);
        try {
            assertThat(await(handler, "HELLO_REQUIRED").path("protocolVersion").asInt()).isEqualTo(1);

            send(session, "{\"type\":\"HELLO\",\"protocolVersion\":1,\"token\":\"" + token + "\"}");
            JsonNode ok = await(handler, "SESSION_OK");
            assertThat(ok.path("roomCode").asText()).matches("[A-HJ-NP-Z2-9]{4}");
            assertThat(ok.path("playerId").asText()).startsWith("p_");
            assertThat(ok.path("room").path("phase").asText()).isEqualTo("LOBBY");

            send(session, "{\"type\":\"PING\"}");
            assertThat(await(handler, "PONG").path("serverTime").asLong()).isPositive();
        } finally {
            session.close();
        }
    }

    @Test
    void commandsBeforeHelloAreRejected() throws Exception {
        QueueHandler handler = new QueueHandler(mapper);
        WebSocketSession session = connect(handler);
        try {
            await(handler, "HELLO_REQUIRED");
            send(session, "{\"type\":\"READY\",\"ready\":true}");

            JsonNode error = await(handler, "ERROR");
            assertThat(error.path("code").asText()).isEqualTo("NOT_AUTHENTICATED");
        } finally {
            session.close();
        }
    }

    @Test
    void unknownMessageTypesReturnAnErrorEnvelope() throws Exception {
        String token = createRoomToken();
        QueueHandler handler = new QueueHandler(mapper);
        WebSocketSession session = connect(handler);
        try {
            await(handler, "HELLO_REQUIRED");
            send(session, "{\"type\":\"HELLO\",\"protocolVersion\":1,\"token\":\"" + token + "\"}");
            await(handler, "SESSION_OK");

            send(session, "{\"type\":\"TELEPORT\"}");
            JsonNode error = await(handler, "ERROR");
            assertThat(error.path("code").asText()).isEqualTo("UNKNOWN_TYPE");
            assertThat(error.path("message").asText()).contains("TELEPORT");
        } finally {
            session.close();
        }
    }

    @Test
    void mismatchedProtocolVersionIsRefused() throws Exception {
        QueueHandler handler = new QueueHandler(mapper);
        WebSocketSession session = connect(handler);
        try {
            await(handler, "HELLO_REQUIRED");
            send(session, "{\"type\":\"PING\",\"protocolVersion\":99}");

            JsonNode error = await(handler, "ERROR");
            assertThat(error.path("code").asText()).isEqualTo("PROTOCOL_VERSION");
        } finally {
            session.close();
        }
    }

    @Test
    void malformedJsonIsRefusedWithoutClosingTheSocket() throws Exception {
        QueueHandler handler = new QueueHandler(mapper);
        WebSocketSession session = connect(handler);
        try {
            await(handler, "HELLO_REQUIRED");
            send(session, "not json at all");

            assertThat(await(handler, "ERROR").path("code").asText()).isEqualTo("BAD_MESSAGE");

            send(session, "{\"type\":\"PING\"}");
            assertThat(await(handler, "ERROR").path("code").asText()).isEqualTo("NOT_AUTHENTICATED");
        } finally {
            session.close();
        }
    }
}
