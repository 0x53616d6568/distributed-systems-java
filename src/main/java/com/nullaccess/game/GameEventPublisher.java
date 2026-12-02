package com.nullaccess.game;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nullaccess.config.ServerProperties;
import com.nullaccess.room.Room;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class GameEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(GameEventPublisher.class);

    private final ObjectMapper mapper;
    private final ServerProperties props;
    private final Map<String, Set<WebSocketSession>> rooms = new ConcurrentHashMap<>();

    public GameEventPublisher(ObjectMapper mapper, ServerProperties props) {
        this.mapper = mapper;
        this.props = props;
    }

    public void register(String roomCode, WebSocketSession session) {
        rooms.computeIfAbsent(roomCode, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    public void unregister(String roomCode, WebSocketSession session) {
        Set<WebSocketSession> set = rooms.get(roomCode);
        if (set != null) {
            set.remove(session);
            if (set.isEmpty()) rooms.remove(roomCode);
        }
    }

    public void broadcast(Room room) {
        Set<WebSocketSession> set = rooms.get(room.code());
        if (set == null || set.isEmpty()) return;
        String payload;
        try {
            payload = mapper.writeValueAsString(room.snapshot(props.protocolVersion()));
        } catch (Exception ex) {
            log.error("Cannot serialize room {} snapshot", room.code(), ex);
            return;
        }
        TextMessage message = new TextMessage(payload);
        for (WebSocketSession session : set) {
            send(session, message);
        }
    }

    public void send(WebSocketSession session, Object payload) {
        try {
            String json = payload instanceof String s ? s : mapper.writeValueAsString(payload);
            send(session, new TextMessage(json));
        } catch (Exception ex) {
            log.debug("Cannot serialize outbound message", ex);
        }
    }

    private void send(WebSocketSession session, TextMessage message) {
        if (!session.isOpen()) {
            removeSession(session);
            return;
        }
        try {
            synchronized (session) {
                session.sendMessage(message);
            }
        } catch (IOException | IllegalStateException ex) {
            log.debug("Dropping WebSocket session {}: {}", session.getId(), ex.getMessage());
            removeSession(session);
        }
    }

    private void removeSession(WebSocketSession session) {
        rooms.values().forEach(set -> set.remove(session));
    }

    public int sessionCount() {
        return rooms.values().stream().mapToInt(Set::size).sum();
    }
}
