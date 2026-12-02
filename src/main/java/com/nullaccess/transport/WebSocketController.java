package com.nullaccess.transport;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nullaccess.config.ServerProperties;
import com.nullaccess.game.GameEventPublisher;
import com.nullaccess.room.RoomService;
import com.nullaccess.security.RateLimiter;
import com.nullaccess.web.GameException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.time.Duration;
import java.util.Map;

@Component
public class WebSocketController extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(WebSocketController.class);
    private static final String ATTR_ROOM = "roomCode";
    private static final String ATTR_PLAYER = "playerId";
    private static final String ATTR_TOKEN = "token";

    private final ObjectMapper mapper;
    private final RoomService roomService;
    private final GameEventPublisher publisher;
    private final ServerProperties props;
    private final RateLimiter rateLimiter;

    public WebSocketController(ObjectMapper mapper, RoomService roomService,
                               GameEventPublisher publisher, ServerProperties props,
                               RateLimiter rateLimiter) {
        this.mapper = mapper;
        this.roomService = roomService;
        this.publisher = publisher;
        this.props = props;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        publisher.send(session, Map.of("type", "HELLO_REQUIRED", "protocolVersion", props.protocolVersion()));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        if (!rateLimiter.allow("ws:" + session.getId(), 120, Duration.ofSeconds(10))) {
            publisher.send(session, ErrorPayload.of("RATE_LIMITED", "Slow down."));
            return;
        }
        ClientMessage msg;
        try {
            msg = mapper.readValue(message.getPayload(), ClientMessage.class);
        } catch (Exception ex) {
            publisher.send(session, ErrorPayload.of("BAD_MESSAGE", "Message is not valid JSON."));
            return;
        }
        if (msg.type() == null || msg.type().isBlank()) {
            publisher.send(session, ErrorPayload.of("BAD_MESSAGE", "Missing message type."));
            return;
        }
        if (msg.protocolVersion() != null && msg.protocolVersion() != props.protocolVersion()) {
            publisher.send(session, ErrorPayload.of("PROTOCOL_VERSION",
                    "This client speaks protocol " + msg.protocolVersion() + "; server expects " + props.protocolVersion() + "."));
            return;
        }
        try {
            if ("HELLO".equals(msg.type())) {
                handleHello(session, msg);
                return;
            }
            String token = (String) session.getAttributes().get(ATTR_TOKEN);
            if (token == null) {
                publisher.send(session, ErrorPayload.of("NOT_AUTHENTICATED", "Send HELLO with your session token first."));
                return;
            }
            switch (msg.type()) {
                case "PING" -> publisher.send(session, Map.of("type", "PONG",
                        "serverTime", System.currentTimeMillis()));
                case "READY" -> roomService.setReady(token, Boolean.TRUE.equals(msg.ready()));
                case "CONFIG_UPDATE" -> roomService.updateConfig(token, msg.config());
                case "START" -> roomService.start(token);
                case "ANSWER" -> roomService.submitAnswer(token, msg.questionId(), msg.answer(),
                        msg.clientRequestId());
                case "USE_POWERUP" -> roomService.usePowerUp(token);
                case "SKIP" -> roomService.skipTurn(token);
                case "REMATCH", "RETURN_LOBBY" -> roomService.rematch(token);
                case "LEAVE" -> roomService.leave(token);
                default -> publisher.send(session, ErrorPayload.of("UNKNOWN_TYPE",
                        "Unknown message type: " + msg.type()));
            }
        } catch (GameException ex) {
            publisher.send(session, ErrorPayload.of(ex.code(), ex.getMessage()));
        } catch (Exception ex) {
            log.error("WebSocket command failed for session {}", session.getId(), ex);
            publisher.send(session, ErrorPayload.of("INTERNAL", "The server could not process that command."));
        }
    }

    private void handleHello(WebSocketSession session, ClientMessage msg) {
        if (msg.token() == null || msg.token().isBlank()) {
            publisher.send(session, ErrorPayload.of("MISSING_SESSION", "HELLO requires a token."));
            return;
        }
        String existing = (String) session.getAttributes().get(ATTR_TOKEN);
        if (existing != null && !existing.equals(msg.token())) {
            publisher.send(session, ErrorPayload.of("SESSION_LOCKED", "This connection is already authenticated."));
            return;
        }
        RoomService.PlayerContext ctx = roomService.reconnect(msg.token(), session.getId());
        session.getAttributes().put(ATTR_ROOM, ctx.room().code());
        session.getAttributes().put(ATTR_PLAYER, ctx.player().id());
        session.getAttributes().put(ATTR_TOKEN, ctx.token());
        publisher.register(ctx.room().code(), session);
        publisher.send(session, Map.of(
                "type", "SESSION_OK",
                "protocolVersion", props.protocolVersion(),
                "roomCode", ctx.room().code(),
                "playerId", ctx.player().id(),
                "room", ctx.room().snapshot(props.protocolVersion())
        ));
        publisher.broadcast(ctx.room());
        log.debug("WebSocket {} attached to room {} as {}", session.getId(), ctx.room().code(), ctx.player().name());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        detach(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("WebSocket transport error on {}: {}", session.getId(), exception.getMessage());
        detach(session);
    }

    private void detach(WebSocketSession session) {
        String roomCode = (String) session.getAttributes().get(ATTR_ROOM);
        String playerId = (String) session.getAttributes().get(ATTR_PLAYER);
        if (roomCode != null) publisher.unregister(roomCode, session);
        if (roomCode != null && playerId != null) {
            roomService.disconnect(roomCode, playerId, session.getId());
        }
    }
}
